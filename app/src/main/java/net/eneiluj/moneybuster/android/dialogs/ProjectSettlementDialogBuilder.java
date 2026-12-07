package net.eneiluj.moneybuster.android.dialogs;

import static androidx.core.content.ContextCompat.startActivity;
import static net.eneiluj.moneybuster.util.SupportUtil.SETTLE_OPTIMAL;
import static net.eneiluj.moneybuster.util.SupportUtil.settleBills;

import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.Spinner;
import android.widget.TableLayout;
import android.widget.TextView;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

import net.eneiluj.moneybuster.R;
import net.eneiluj.moneybuster.android.ui.UserAdapter;
import net.eneiluj.moneybuster.android.ui.UserItem;
import net.eneiluj.moneybuster.model.DBBill;
import net.eneiluj.moneybuster.model.DBBillOwer;
import net.eneiluj.moneybuster.model.DBMember;
import net.eneiluj.moneybuster.model.DBProject;
import net.eneiluj.moneybuster.model.Transaction;
import net.eneiluj.moneybuster.persistence.MoneyBusterSQLiteOpenHelper;
import net.eneiluj.moneybuster.theme.ThemedMaterialAlertDialogBuilder;
import net.eneiluj.moneybuster.util.IRefreshBillsListCallback;
import net.eneiluj.moneybuster.util.SupportUtil;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


public class ProjectSettlementDialogBuilder {

    private static final String TAG = ProjectSettlementDialogBuilder.class.getSimpleName();

    private final Context context;
    private final MoneyBusterSQLiteOpenHelper db;
    private final DBProject proj;
    private final long projectId;
    private final IRefreshBillsListCallback callback;

    private View view;

    public ProjectSettlementDialogBuilder(
            @NonNull Context context,
            @NonNull MoneyBusterSQLiteOpenHelper db,
            @NonNull DBProject proj,
            @NonNull IRefreshBillsListCallback callback
    ) {
        this.context = context;
        this.db = db;
        this.proj = proj;
        this.projectId = proj.getId();
        this.callback = callback;
    }

    public AlertDialog show() {
        AlertDialog.Builder builder = new ThemedMaterialAlertDialogBuilder(context);

        builder.setTitle(context.getString(R.string.settle_dialog_title));
        builder.setIcon(R.drawable.ic_compare_arrows_grey_24dp);
        // close button at the very bottom (neutral = last in the stacked buttons)
        builder.setNeutralButton(R.string.simple_close, (DialogInterface dialog, int which) -> dialog.dismiss());

        String projectName;
        if (proj.getName() == null) {
            projectName = proj.getRemoteId();
        } else {
            projectName = proj.getName();
        }

        // show member list
        List<DBMember> memberList = db.getMembersOfProject(projectId, null);
        List<String> nameList = new ArrayList<>();
        List<String> idList = new ArrayList<>();
        nameList.add(context.getString(R.string.center_none));
        idList.add(String.valueOf(0));
        for (DBMember member : memberList) {
            //if (member.isActivated() || member.getId() == bill.getPayerId()) {
            nameList.add(member.getName());
            idList.add(String.valueOf(member.getId()));
            //}
        }
        List<UserItem> userList = new ArrayList<>();
        for (int i = 0; i < nameList.size(); i++) {
            userList.add(new UserItem(Long.valueOf(idList.get(i)), nameList.get(i)));
        }

        // get stats
        Map<Long, Integer> membersNbBills = new HashMap<>();
        HashMap<Long, Double> membersBalance = new HashMap<>();
        HashMap<Long, Double> membersPaid = new HashMap<>();
        HashMap<Long, Double> membersSpent = new HashMap<>();

        int nbBills = SupportUtil.getStatsOfProject(
                proj.getId(), db,
                membersNbBills, membersBalance, membersPaid, membersSpent,
                -1000, -1000, null, null
        );

        List<DBMember> membersSortedByName = db.getMembersOfProject(proj.getId(), MoneyBusterSQLiteOpenHelper.key_name);

        // get members names per id
        final Map<Long, String> memberIdToName = new HashMap<>();
        for (DBMember m : membersSortedByName) {
            memberIdToName.put(m.getId(), m.getName());
        }

        // check if expenses are already balanced
        final List<Transaction> transactions_check_balanced = settleBills(membersSortedByName, membersBalance, SETTLE_OPTIMAL);
        if (transactions_check_balanced == null || transactions_check_balanced.size() == 0) {
            view = LayoutInflater.from(context).inflate(R.layout.dialog_project_settlement_balanced, null);
            builder.setView(view);
            return builder.show();
        }

        view = LayoutInflater.from(context).inflate(R.layout.dialog_project_settlement, null);
        builder.setView(view);

        // table header
        @ColorInt int headerColor = ContextCompat.getColor(context, R.color.fg_default_low);
        TextView hwho = view.findViewById(R.id.header_who);
        hwho.setTextColor(headerColor);
        TextView htowhom = view.findViewById(R.id.header_towhom);
        htowhom.setTextColor(headerColor);
        TextView hhowmuch = view.findViewById(R.id.header_howmuch);
        hhowmuch.setTextColor(headerColor);

        UserAdapter userAdapter = new UserAdapter(context, userList);
        Spinner centerMemberSpinner = view.findViewById(R.id.memberCenterSpinner);
        centerMemberSpinner.setAdapter(userAdapter);
        centerMemberSpinner.getSelectedItemPosition();

        view.findViewById(R.id.settleModeInfo).setOnClickListener(v ->
                new ThemedMaterialAlertDialogBuilder(context)
                        .setTitle(R.string.settle_modes_title)
                        .setMessage(R.string.settle_modes_explanation)
                        .setPositiveButton(R.string.simple_close, null)
                        .show());

        // main action on top: apply the settlement by creating the reimbursement bills
        builder.setPositiveButton(R.string.simple_create_bills, (DialogInterface dialog, int which) -> {
                    UserItem item = (UserItem) centerMemberSpinner.getSelectedItem();
                    final List<Transaction> transactions = settleBills(membersSortedByName, membersBalance, item.getId());
                    if (transactions == null || transactions.size() == 0) {
                        return;
                    }
                    createBillsFromTransactions(projectId, transactions);
                }
        );
        builder.setNegativeButton(R.string.simple_settle_share, (DialogInterface dialog, int which) -> {
                    UserItem item = (UserItem) centerMemberSpinner.getSelectedItem();
                    Intent chooserIntent = buildShareIntent(context, db, proj, item.getId());
                    if (chooserIntent != null) {
                        startActivity(context, chooserIntent, null);
                    }
                }
        );

        // center spinner event
        centerMemberSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (position < 0) return;

                UserItem item = (UserItem) centerMemberSpinner.getSelectedItem();
                Log.d(TAG, "CENTER ON " + item.getId() + " " + item.getName());
                updateSettlement(membersBalance, memberIdToName, item.getId());
            }

            @Override
            public void onNothingSelected(AdapterView<?> parentView) {
                Log.d(TAG, "CENTER NOTHING");
            }
        });

        UserItem item = (UserItem) centerMemberSpinner.getSelectedItem();
        updateSettlement(membersBalance, memberIdToName, item.getId());

        return builder.show();
    }

    /**
     * Chooser intent to share the settlement of a project: the transactions, the list of bills
     * and the link to the Cospend project. Null if there is nothing to settle.
     * Also used by the debt reminder notifications.
     */
    @androidx.annotation.Nullable
    public static Intent buildShareIntent(
            @NonNull Context context, @NonNull MoneyBusterSQLiteOpenHelper db,
            @NonNull DBProject proj, long centerMemberId
    ) {
        String projectName = proj.getName() == null ? proj.getRemoteId() : proj.getName();
        Map<Long, Integer> membersNbBills = new HashMap<>();
        HashMap<Long, Double> membersBalance = new HashMap<>();
        HashMap<Long, Double> membersPaid = new HashMap<>();
        HashMap<Long, Double> membersSpent = new HashMap<>();
        SupportUtil.getStatsOfProject(
                proj.getId(), db,
                membersNbBills, membersBalance, membersPaid, membersSpent,
                -1000, -1000, null, null
        );
        List<DBMember> members = db.getMembersOfProject(proj.getId(), MoneyBusterSQLiteOpenHelper.key_name);
        Map<Long, String> memberIdToName = new HashMap<>();
        for (DBMember m : members) {
            memberIdToName.put(m.getId(), m.getName());
        }
        List<Transaction> transactions = settleBills(members, membersBalance, centerMemberId);
        if (transactions == null || transactions.isEmpty()) {
            return null;
        }
        StringBuilder text = new StringBuilder(context.getString(R.string.share_settle_intro, projectName)).append("\n");
        for (Transaction t : transactions) {
            double amount = Math.round(t.getAmount() * 100.0) / 100.0;
            text.append("\n").append(context.getString(
                    R.string.share_settle_sentence,
                    memberIdToName.get(t.getOwerMemberId()),
                    memberIdToName.get(t.getReceiverMemberId()),
                    amount
            ));
        }
        // list of all the project bills
        text.append(buildBillsTable(context, db, proj, memberIdToName));
        // link to the project in Cospend (opens in the app if installed)
        String serverUrl = proj.getServerUrl();
        if (serverUrl != null && serverUrl.contains("/apps/cospend")) {
            text.append("\n\nCospend: ").append(serverUrl.replaceAll("/+$", "")).append("/p/").append(proj.getRemoteId());
        }
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.share_settle_title, projectName));
        shareIntent.putExtra(Intent.EXTRA_TEXT, text.toString());
        return Intent.createChooser(shareIntent, context.getString(R.string.share_settle_title, projectName));
    }

    /**
     * List of all the project bills for the shared text:
     * "• 03/12/26 · 17,00 €", "   - Aterkia Maren", "   - Imanol → Imanol, Olatz".
     */
    private static String buildBillsTable(Context context, MoneyBusterSQLiteOpenHelper db, DBProject proj,
                                          Map<Long, String> memberIdToName) {
        List<DBBill> bills = db.getBillsOfProject(proj.getId());
        String currency = proj.getCurrencyName();
        String currencySuffix = (currency == null || currency.trim().isEmpty()) ? "" : " " + currency.trim();
        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT);
        java.text.DateFormat dateFormat = net.eneiluj.moneybuster.util.DateUtils.getDateFormat(context);

        StringBuilder sb = new StringBuilder();
        double total = 0;
        int count = 0;
        for (DBBill bill : bills) {
            if (bill.getState() == DBBill.STATE_DELETED) {
                continue;
            }
            if (count == 0) {
                sb.append("\n\n").append(context.getString(R.string.share_settle_bills_header)).append("\n");
            }
            String date = bill.getDate();
            try {
                date = dateFormat.format(sdf.parse(bill.getDate()));
            } catch (Exception e) {
                // keep the date as is
            }
            String what = android.text.Html.fromHtml(bill.getWhat()).toString();
            double amount = Math.round(bill.getAmount() * 100.0) / 100.0;
            sb.append("\n• ").append(date)
                    .append(" · ").append(String.format(java.util.Locale.getDefault(), "%.2f", amount)).append(currencySuffix)
                    .append("\n   - ").append(what);
            StringBuilder owers = new StringBuilder();
            for (long owerId : bill.getBillOwersIds()) {
                if (owers.length() > 0) owers.append(", ");
                String n = memberIdToName.get(owerId);
                owers.append(n == null ? "?" : n);
            }
            String payer = memberIdToName.get(bill.getPayerId());
            sb.append("\n   - ").append(payer == null ? "?" : payer).append(" \u2192 ").append(owers);
            total += bill.getAmount();
            count++;
        }
        if (count > 0) {
            double rTotal = Math.round(total * 100.0) / 100.0;
            sb.append("\n\n").append(context.getString(
                    R.string.share_settle_bills_total,
                    String.format(java.util.Locale.getDefault(), "%.2f", rTotal) + currencySuffix));
        }
        return sb.toString();
    }

    private void updateSettlement(
            HashMap<Long, Double> membersBalance,
            Map<Long, String> memberIdToName,
            long memberId
    ) {
        List<DBMember> membersSortedByName = db.getMembersOfProject(projectId, MoneyBusterSQLiteOpenHelper.key_name);
        final List<Transaction> transactions = settleBills(membersSortedByName, membersBalance, memberId);
        if (transactions == null || transactions.size() == 0) {
            return;
        }

        final TableLayout tl = view.findViewById(R.id.settleTable);
        //tl.removeAllViews();
        // clear table
        int i;
        for (i = tl.getChildCount() - 1; i > 0; i--) {
            tl.removeViewAt(i);
        }

        @ColorInt int rowColor = ContextCompat.getColor(context, R.color.fg_default);
        for (Transaction t : transactions) {
            View row = LayoutInflater.from(context).inflate(R.layout.settle_row, null);
            TextView wv = row.findViewById(R.id.settle_who);
            wv.setTextColor(rowColor);
            wv.setText(memberIdToName.get(t.getOwerMemberId()));

            TextView pv = row.findViewById(R.id.settle_towhom);
            pv.setTextColor(rowColor);
            pv.setText(memberIdToName.get(t.getReceiverMemberId()));

            TextView sv = row.findViewById(R.id.settle_howmuch);
            sv.setTextColor(rowColor);
            double amount = Math.round(t.getAmount() * 100.0) / 100.0;
            sv.setText(SupportUtil.normalNumberFormat.format(amount));

            tl.addView(row);
        }
    }

    private void createBillsFromTransactions(long projectId, List<Transaction> transactions) {
        long timestamp = System.currentTimeMillis() / 1000;

        for (Transaction t : transactions) {
            long owerId = t.getOwerMemberId();
            long receiverId = t.getReceiverMemberId();
            //double amount = Math.round(t.getAmount() * 100.0) / 100.0;
            double amount = t.getAmount();
            DBBill bill = new DBBill(
                    0, 0, projectId, owerId, amount,
                    timestamp, context.getString(R.string.settle_bill_what),
                    DBBill.STATE_ADDED, DBBill.NON_REPEATED,
                    DBBill.PAYMODE_NONE, DBBill.CATEGORY_NONE,
                    "", DBBill.PAYMODE_ID_NONE);
            bill.getBillOwers().add(new DBBillOwer(0, 0, receiverId));
            db.addBill(bill);
        }
        callback.refreshLists(true);
    }

}
