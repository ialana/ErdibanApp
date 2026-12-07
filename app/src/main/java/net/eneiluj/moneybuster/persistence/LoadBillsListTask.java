package net.eneiluj.moneybuster.persistence;

import android.content.Context;
import android.os.AsyncTask;
import android.text.Html;
import android.text.SpannableString;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;
import androidx.core.content.ContextCompat;

import net.eneiluj.moneybuster.R;
import net.eneiluj.moneybuster.model.Category;
import net.eneiluj.moneybuster.model.DBBill;
import net.eneiluj.moneybuster.model.DBProject;
import net.eneiluj.moneybuster.model.Item;
import net.eneiluj.moneybuster.model.SectionItem;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class LoadBillsListTask extends AsyncTask<Void, Void, List<Item>> {

    private final Context context;
    private final BillsLoadedListener callback;
    private final Category category;
    private final CharSequence searchQuery;
    private final long projectId;

    private SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
    private java.text.DateFormat dateFormat;

    public LoadBillsListTask(@NonNull Context context, @NonNull BillsLoadedListener callback, @NonNull Category category, @Nullable CharSequence searchQuery, @NonNull Long projectId) {
        this.context = context;
        this.callback = callback;
        this.category = category;
        this.searchQuery = searchQuery;
        this.projectId = projectId;

        dateFormat = net.eneiluj.moneybuster.util.DateUtils.getDateFormat(context);
    }

    @Override
    protected List<Item> doInBackground(Void... voids) {
        List<DBBill> billList;
        MoneyBusterSQLiteOpenHelper db = MoneyBusterSQLiteOpenHelper.getInstance(context);

        if (projectId != 0) {
            billList = db.searchBills(searchQuery, projectId);
        } else {
            billList = new ArrayList<>();
        }

        return fillListTitle(billList);
    }

    private DBBill colorTheBill(DBBill dbBill) {
        if (!TextUtils.isEmpty(searchQuery) && !searchQuery.toString().startsWith("+")
            &&  !searchQuery.toString().startsWith("-") && !searchQuery.toString().startsWith("@")
        ) {
            SpannableString spannableString = new SpannableString(dbBill.getWhat());
            Matcher matcher = Pattern.compile("(" + searchQuery + ")", Pattern.CASE_INSENSITIVE).matcher(spannableString);
            while (matcher.find()) {
                spannableString.setSpan(
                        new ForegroundColorSpan(
                                //context.getResources().getColor(R.color.primary_dark)
                                ContextCompat.getColor(context, R.color.bg_attention)
                        ),
                        matcher.start(), matcher.end(), 0);
            }

            dbBill.setWhat(Html.toHtml(spannableString));
        }

        return dbBill;
    }

    @NonNull
    @WorkerThread
    private List<Item> fillListTitle(@NonNull List<DBBill> billList) {
        List<DBBill> filtered = new ArrayList<>();
        for (DBBill bill : billList) {
            if (category.memberName == null ||
                    category.memberId.equals(bill.getPayerId()) ||
                    bill.getBillOwersIds().indexOf(category.memberId) != -1
            ) {
                filtered.add(colorTheBill(bill));
            }
        }
        return groupByMonth(filtered);
    }

    /**
     * Inserts a header per month ("December 2026  79.36 €") before the bills of that month.
     * Bills already come sorted by descending date. The month total does not include
     * reimbursements nor settlement bills.
     */
    @NonNull
    @WorkerThread
    private List<Item> groupByMonth(@NonNull List<DBBill> bills) {
        List<Item> itemList = new ArrayList<>();
        if (bills.isEmpty()) {
            return itemList;
        }
        MoneyBusterSQLiteOpenHelper db = MoneyBusterSQLiteOpenHelper.getInstance(context);
        String currency = null;
        DBProject project = db.getProject(projectId);
        if (project != null) {
            currency = project.getCurrencyName();
        }
        final String currencySuffix = (currency == null || currency.trim().isEmpty()) ? "" : " " + currency.trim();
        final String settleWhat = context.getString(R.string.settle_bill_what);
        SimpleDateFormat monthFormat = new SimpleDateFormat("LLLL yyyy", Locale.getDefault());

        String currentKey = null;
        SectionItem currentSection = null;
        double currentTotal = 0;
        for (DBBill bill : bills) {
            String date = bill.getDate();
            String key = (date != null && date.length() >= 7) ? date.substring(0, 7) : "";
            if (!key.equals(currentKey)) {
                if (currentSection != null) {
                    currentSection.setTotal(formatAmount(currentTotal) + currencySuffix);
                }
                String title = key;
                try {
                    title = monthFormat.format(sdf.parse(key + "-01"));
                    if (!title.isEmpty()) {
                        title = title.substring(0, 1).toUpperCase(Locale.getDefault()) + title.substring(1);
                    }
                } catch (Exception e) {
                    // keep the yyyy-MM key as the title
                }
                currentSection = new SectionItem(title);
                currentSection.setKey(projectId + ":" + key);
                currentSection.setAlwaysExpanded(searchQuery != null && searchQuery.length() > 0);
                itemList.add(currentSection);
                currentKey = key;
                currentTotal = 0;
            }
            boolean isReimbursement = bill.getCategoryRemoteId() == DBBill.CATEGORY_REIMBURSEMENT
                    || settleWhat.equals(bill.getWhat());
            if (!isReimbursement) {
                currentTotal += bill.getAmount();
            }
            itemList.add(bill);
        }
        if (currentSection != null) {
            currentSection.setTotal(formatAmount(currentTotal) + currencySuffix);
        }
        return itemList;
    }

    private static String formatAmount(double amount) {
        double rounded = Math.round(amount * 100.0) / 100.0;
        return String.format(Locale.getDefault(), "%.2f", rounded);
    }

    @Override
    protected void onPostExecute(List<Item> ljItems) {
        callback.onBillsLoaded(ljItems, category.memberName == null);
    }

    public interface BillsLoadedListener {
        void onBillsLoaded(List<Item> ljItems, boolean showCategory);
    }
}
