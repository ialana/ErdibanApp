package net.eneiluj.moneybuster.util;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import net.eneiluj.moneybuster.service.DebtReminderWorker;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Per-project debt reminders, stored on this device only (SharedPreferences).
 * A daily background job (DebtReminderWorker, around REMINDER_HOUR) checks which reminders are
 * due and shows a notification with the debts of the member chosen as "me".
 */
public final class DebtReminders {

    public static final int MODE_NONE = 0;
    public static final int MODE_ONCE = 1;
    public static final int MODE_WEEKLY = 2;
    public static final int MODE_MONTHLY = 3;

    public static final int REMINDER_HOUR = 10;

    private static final String PREFS = "debt_reminders";
    private static final String WORK_NAME = "debt_reminders";

    public static class Config {
        public int mode = MODE_NONE;
        /** MODE_ONCE: ISO date (yyyy-MM-dd) */
        public String date;
        /** MODE_WEEKLY: 1 = Monday ... 7 = Sunday */
        public int dayOfWeek = 1;
        /** MODE_MONTHLY: 1..31, the last day of shorter months is used instead */
        public int dayOfMonth = 1;
        /** Local id of the member that represents the user of this phone */
        public long memberId;
        /** ISO date of the last notification, to notify at most once a day */
        public String lastFired;
    }

    private DebtReminders() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    @NonNull
    public static Config get(@NonNull Context context, long projectId) {
        SharedPreferences p = prefs(context);
        String k = projectId + ".";
        Config c = new Config();
        c.mode = p.getInt(k + "mode", MODE_NONE);
        c.date = p.getString(k + "date", null);
        c.dayOfWeek = p.getInt(k + "dayOfWeek", 1);
        c.dayOfMonth = p.getInt(k + "dayOfMonth", 1);
        c.memberId = p.getLong(k + "memberId", 0);
        c.lastFired = p.getString(k + "lastFired", null);
        return c;
    }

    public static void save(@NonNull Context context, long projectId, @NonNull Config c) {
        String k = projectId + ".";
        prefs(context).edit()
                .putInt(k + "mode", c.mode)
                .putString(k + "date", c.date)
                .putInt(k + "dayOfWeek", c.dayOfWeek)
                .putInt(k + "dayOfMonth", c.dayOfMonth)
                .putLong(k + "memberId", c.memberId)
                .putString(k + "lastFired", c.lastFired)
                .apply();
        schedule(context);
    }

    public static void remove(@NonNull Context context, long projectId) {
        String k = projectId + ".";
        SharedPreferences.Editor e = prefs(context).edit();
        for (String key : new ArrayList<>(prefs(context).getAll().keySet())) {
            if (key.startsWith(k)) {
                e.remove(key);
            }
        }
        e.apply();
    }

    /** Ids of the projects with an active reminder. */
    @NonNull
    public static List<Long> projectsWithReminders(@NonNull Context context) {
        List<Long> ids = new ArrayList<>();
        for (String key : prefs(context).getAll().keySet()) {
            if (key.endsWith(".mode")) {
                try {
                    long id = Long.parseLong(key.substring(0, key.length() - ".mode".length()));
                    if (get(context, id).mode != MODE_NONE) {
                        ids.add(id);
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return ids;
    }

    /** True if the reminder should notify today (and has not done it yet). */
    public static boolean isDue(@NonNull Config c, @NonNull LocalDate today) {
        if (today.toString().equals(c.lastFired)) {
            return false;
        }
        switch (c.mode) {
            case MODE_ONCE:
                try {
                    // also fires later if the phone was off or the job did not run that day
                    return c.date != null && !today.isBefore(LocalDate.parse(c.date));
                } catch (Exception e) {
                    return false;
                }
            case MODE_WEEKLY:
                return today.getDayOfWeek().getValue() == c.dayOfWeek;
            case MODE_MONTHLY:
                int day = Math.min(c.dayOfMonth, today.lengthOfMonth());
                return today.getDayOfMonth() == day;
            default:
                return false;
        }
    }

    /**
     * Member of the project linked (in Cospend) to the Nextcloud account configured in the app,
     * or 0 if there is none (projects joined by link and password, local or IHateMoney projects,
     * members not linked to a Nextcloud user, no account).
     */
    public static long detectMyMember(@NonNull Context context,
                                      @NonNull net.eneiluj.moneybuster.persistence.MoneyBusterSQLiteOpenHelper db,
                                      long projectId) {
        String user = accountUserId(context);
        if (user == null || user.isEmpty()) {
            return 0;
        }
        for (net.eneiluj.moneybuster.model.DBMember m : db.getMembersOfProject(projectId, null)) {
            if (user.equalsIgnoreCase(m.getNcUserId())) {
                return m.getId();
            }
        }
        return 0;
    }

    /** Member used for the reminders of a project: the one chosen by the user, else the detected one. */
    public static long effectiveMember(@NonNull Context context,
                                       @NonNull net.eneiluj.moneybuster.persistence.MoneyBusterSQLiteOpenHelper db,
                                       long projectId, @NonNull Config config) {
        if (config.memberId != 0 && db.getMember(config.memberId) != null) {
            return config.memberId;
        }
        return detectMyMember(context, db, projectId);
    }

    @androidx.annotation.Nullable
    private static String accountUserId(@NonNull Context context) {
        if (!net.eneiluj.moneybuster.persistence.MoneyBusterServerSyncHelper.isNextcloudAccountConfigured(context)) {
            return null;
        }
        android.content.SharedPreferences prefs = androidx.preference.PreferenceManager.getDefaultSharedPreferences(context);
        if (prefs.getBoolean(net.eneiluj.moneybuster.android.activity.AccountActivity.SETTINGS_USE_SSO, false)) {
            try {
                return com.nextcloud.android.sso.helper.SingleAccountHelper.getCurrentSingleSignOnAccount(context).userId;
            } catch (Exception e) {
                return null;
            }
        }
        return prefs.getString(net.eneiluj.moneybuster.android.activity.AccountActivity.SETTINGS_USERNAME, null);
    }

    /** Runs the reminder of a project now, for the given member, to check the notification. */
    public static void testNow(@NonNull Context context, long projectId, long memberId) {
        androidx.work.OneTimeWorkRequest request = new androidx.work.OneTimeWorkRequest.Builder(DebtReminderWorker.class)
                .setInputData(new androidx.work.Data.Builder()
                        .putLong(DebtReminderWorker.KEY_TEST_PROJECT, projectId)
                        .putLong(DebtReminderWorker.KEY_TEST_MEMBER, memberId)
                        .build())
                .build();
        WorkManager.getInstance(context.getApplicationContext()).enqueue(request);
    }

    /**
     * Schedules the daily check around REMINDER_HOUR if any project has a reminder,
     * and cancels it otherwise. Safe to call often (keeps an existing schedule).
     */
    public static void schedule(@NonNull Context context) {
        WorkManager wm = WorkManager.getInstance(context.getApplicationContext());
        if (projectsWithReminders(context).isEmpty()) {
            wm.cancelUniqueWork(WORK_NAME);
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime next = now.toLocalDate().atTime(REMINDER_HOUR, 0);
        if (!next.isAfter(now)) {
            next = next.plusDays(1);
        }
        long delayMinutes = Duration.between(now, next).toMinutes();
        PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(DebtReminderWorker.class, 1, TimeUnit.DAYS)
                .setInitialDelay(delayMinutes, TimeUnit.MINUTES)
                .build();
        wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request);
    }
}
