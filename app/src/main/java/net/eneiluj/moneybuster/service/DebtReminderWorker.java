package net.eneiluj.moneybuster.service;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import net.eneiluj.moneybuster.R;
import net.eneiluj.moneybuster.android.activity.BillsListViewActivity;
import net.eneiluj.moneybuster.android.dialogs.ProjectSettlementDialogBuilder;
import net.eneiluj.moneybuster.model.DBMember;
import net.eneiluj.moneybuster.model.DBProject;
import net.eneiluj.moneybuster.model.Transaction;
import net.eneiluj.moneybuster.persistence.MoneyBusterSQLiteOpenHelper;
import net.eneiluj.moneybuster.util.DebtReminders;
import net.eneiluj.moneybuster.util.SupportUtil;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Daily job: for each project whose reminder is due today, notifies the debts of the member
 * chosen as "me" (what I owe and what I am owed), with actions to open the project and to
 * share the settlement.
 */
public class DebtReminderWorker extends Worker {

    public static final String CHANNEL_ID = "debt_reminders";
    /** Input for a test run: notify this project now, for this member, ignoring the schedule */
    public static final String KEY_TEST_PROJECT = "test_project_id";
    public static final String KEY_TEST_MEMBER = "test_member_id";
    private static final int NOTIFICATION_ID_BASE = 700000;

    public DebtReminderWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context ctx = getApplicationContext();
        MoneyBusterSQLiteOpenHelper db = MoneyBusterSQLiteOpenHelper.getInstance(ctx);

        long testProject = getInputData().getLong(KEY_TEST_PROJECT, 0);
        if (testProject != 0) {
            DBProject project = db.getProject(testProject);
            if (project != null) {
                List<String> lines = myDebts(ctx, db, project, getInputData().getLong(KEY_TEST_MEMBER, 0));
                if (lines.isEmpty()) {
                    lines.add(ctx.getString(R.string.reminder_no_debts));
                }
                notify(ctx, db, project, lines);
            }
            return Result.success();
        }

        LocalDate today = LocalDate.now();
        for (long projectId : DebtReminders.projectsWithReminders(ctx)) {
            DebtReminders.Config config = DebtReminders.get(ctx, projectId);
            DBProject project = db.getProject(projectId);
            if (project == null) {
                DebtReminders.remove(ctx, projectId);
                continue;
            }
            if (!DebtReminders.isDue(config, today)) {
                continue;
            }
            List<String> lines = myDebts(ctx, db, project, DebtReminders.effectiveMember(ctx, db, projectId, config));
            if (!lines.isEmpty()) {
                notify(ctx, db, project, lines);
            }
            config.lastFired = today.toString();
            if (config.mode == DebtReminders.MODE_ONCE) {
                config.mode = DebtReminders.MODE_NONE;
            }
            DebtReminders.save(ctx, projectId, config);
        }
        return Result.success();
    }

    /** "You → Maren: 28.00 €", "Oihan → you: 14.80 €" for the transactions of the member. */
    @NonNull
    private static List<String> myDebts(Context ctx, MoneyBusterSQLiteOpenHelper db, DBProject project, long me) {
        List<String> lines = new ArrayList<>();
        Map<Long, Integer> nbBills = new HashMap<>();
        HashMap<Long, Double> balance = new HashMap<>();
        HashMap<Long, Double> paid = new HashMap<>();
        HashMap<Long, Double> spent = new HashMap<>();
        SupportUtil.getStatsOfProject(project.getId(), db, nbBills, balance, paid, spent,
                -1000, -1000, null, null);
        List<DBMember> members = db.getMembersOfProject(project.getId(), MoneyBusterSQLiteOpenHelper.key_name);
        Map<Long, String> names = new HashMap<>();
        for (DBMember m : members) {
            names.put(m.getId(), m.getName());
        }
        List<Transaction> transactions = SupportUtil.settleBills(members, balance, SupportUtil.SETTLE_OPTIMAL);
        if (transactions == null) {
            return lines;
        }
        String currency = project.getCurrencyName();
        String suffix = (currency == null || currency.trim().isEmpty()) ? "" : " " + currency.trim();
        for (Transaction t : transactions) {
            String amount = String.format(Locale.getDefault(), "%.2f", Math.round(t.getAmount() * 100.0) / 100.0) + suffix;
            if (t.getOwerMemberId() == me && names.containsKey(t.getReceiverMemberId())) {
                lines.add(ctx.getString(R.string.reminder_you_owe, names.get(t.getReceiverMemberId()), amount));
            } else if (t.getReceiverMemberId() == me && names.containsKey(t.getOwerMemberId())) {
                lines.add(ctx.getString(R.string.reminder_owes_you, names.get(t.getOwerMemberId()), amount));
            }
        }
        return lines;
    }

    private static void notify(Context ctx, MoneyBusterSQLiteOpenHelper db, DBProject project, List<String> lines) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        NotificationManager nm = ctx.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(
                CHANNEL_ID, ctx.getString(R.string.reminders_title), NotificationManager.IMPORTANCE_DEFAULT));

        int requestCode = (int) (project.getId() % 100000);
        String name = project.getName() == null ? project.getRemoteId() : project.getName();

        Intent open = new Intent(ctx, BillsListViewActivity.class);
        open.putExtra(BillsListViewActivity.PARAM_PROJECT_TO_SELECT, project.getId());
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPending = PendingIntent.getActivity(ctx, requestCode, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        StringBuilder text = new StringBuilder();
        for (String line : lines) {
            if (text.length() > 0) text.append("\n");
            text.append(line);
        }

        NotificationCompat.Builder builder = new NotificationCompat.Builder(ctx, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_euro_grey_24dp)
                .setContentTitle(ctx.getString(R.string.reminder_notification_title, name))
                .setContentText(lines.get(0))
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(openPending)
                .setAutoCancel(true)
                .addAction(0, ctx.getString(R.string.reminder_action_open), openPending);

        Intent share = ProjectSettlementDialogBuilder.buildShareIntent(ctx, db, project, SupportUtil.SETTLE_OPTIMAL);
        if (share != null) {
            share.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            PendingIntent sharePending = PendingIntent.getActivity(ctx, requestCode + 100000, share,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            builder.addAction(0, ctx.getString(R.string.simple_settle_share), sharePending);
        }
        NotificationManagerCompat.from(ctx).notify(NOTIFICATION_ID_BASE + requestCode, builder.build());
    }
}
