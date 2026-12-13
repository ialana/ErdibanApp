package net.eneiluj.moneybuster.android.dialogs;

import android.app.DatePickerDialog;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;

import com.google.android.material.button.MaterialButton;

import net.eneiluj.moneybuster.R;
import net.eneiluj.moneybuster.android.ui.UserAdapter;
import net.eneiluj.moneybuster.android.ui.UserItem;
import net.eneiluj.moneybuster.model.DBMember;
import net.eneiluj.moneybuster.model.DBProject;
import net.eneiluj.moneybuster.persistence.MoneyBusterSQLiteOpenHelper;
import net.eneiluj.moneybuster.theme.ThemedMaterialAlertDialogBuilder;
import net.eneiluj.moneybuster.util.DateUtils;
import net.eneiluj.moneybuster.util.DebtReminders;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Configures the debt reminder of a project on this phone: which member is "me" and when to
 * be reminded (never, on a given day, every week or every month).
 */
public class ProjectRemindersDialogBuilder {

    /** Placeholder item of the member spinner: no member chosen yet */
    private static final long NO_MEMBER = 0;

    private final Context context;
    private final MoneyBusterSQLiteOpenHelper db;
    private final DBProject project;
    private LocalDate date;

    public ProjectRemindersDialogBuilder(@NonNull Context context, @NonNull MoneyBusterSQLiteOpenHelper db,
                                         @NonNull DBProject project) {
        this.context = context;
        this.db = db;
        this.project = project;
    }

    public void show() {
        DebtReminders.Config config = DebtReminders.get(context, project.getId());
        View view = LayoutInflater.from(context).inflate(R.layout.dialog_project_reminders, null);

        // who am I
        Spinner memberSpinner = view.findViewById(R.id.reminderMember);
        List<DBMember> members = db.getMembersOfProject(project.getId(), MoneyBusterSQLiteOpenHelper.key_name);
        List<UserItem> users = new ArrayList<>();
        // the member chosen before, else the one linked to the Nextcloud account
        long me0 = DebtReminders.effectiveMember(context, db, project.getId(), config);
        int selectedMember = -1;
        for (int i = 0; i < members.size(); i++) {
            DBMember m = members.get(i);
            users.add(new UserItem(m.getId(), m.getName()));
            if (me0 != 0 && m.getId() == me0) {
                selectedMember = i;
            }
        }
        // Unknown member: nothing is preselected, the user must choose who they are (with the
        // first member preselected, a reminder saved without looking notified someone else's debts).
        if (selectedMember < 0) {
            users.add(0, new UserItem(NO_MEMBER, context.getString(R.string.reminders_choose_member)));
        }
        memberSpinner.setAdapter(new UserAdapter(context, users));
        if (selectedMember >= 0) {
            memberSpinner.setSelection(selectedMember);
        }

        // when
        Spinner frequency = view.findViewById(R.id.reminderFrequency);
        frequency.setAdapter(simpleAdapter(new String[]{
                context.getString(R.string.reminders_freq_none),
                context.getString(R.string.reminders_freq_once),
                context.getString(R.string.reminders_freq_weekly),
                context.getString(R.string.reminders_freq_monthly)
        }));
        MaterialButton dateButton = view.findViewById(R.id.reminderDate);
        Spinner dayOfWeek = view.findViewById(R.id.reminderDayOfWeek);
        Spinner dayOfMonth = view.findViewById(R.id.reminderDayOfMonth);

        Locale locale = context.getResources().getConfiguration().getLocales().get(0);
        String[] weekDays = new String[7];
        for (int i = 0; i < 7; i++) {
            String n = DayOfWeek.of(i + 1).getDisplayName(TextStyle.FULL_STANDALONE, locale);
            weekDays[i] = n.substring(0, 1).toUpperCase(locale) + n.substring(1);
        }
        dayOfWeek.setAdapter(simpleAdapter(weekDays));
        dayOfWeek.setSelection(Math.max(0, Math.min(6, config.dayOfWeek - 1)));
        String[] monthDays = new String[31];
        for (int i = 0; i < 31; i++) {
            monthDays[i] = context.getString(R.string.reminders_day_of_month, i + 1);
        }
        dayOfMonth.setAdapter(simpleAdapter(monthDays));
        dayOfMonth.setSelection(Math.max(0, Math.min(30, config.dayOfMonth - 1)));

        try {
            date = config.date != null ? LocalDate.parse(config.date) : LocalDate.now().plusDays(1);
        } catch (Exception e) {
            date = LocalDate.now().plusDays(1);
        }
        updateDateButton(dateButton);
        dateButton.setOnClickListener(v -> new DatePickerDialog(context, (picker, y, m, d) -> {
            date = LocalDate.of(y, m + 1, d);
            updateDateButton(dateButton);
        }, date.getYear(), date.getMonthValue() - 1, date.getDayOfMonth()).show());

        frequency.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View v, int position, long id) {
                dateButton.setVisibility(position == DebtReminders.MODE_ONCE ? View.VISIBLE : View.GONE);
                dayOfWeek.setVisibility(position == DebtReminders.MODE_WEEKLY ? View.VISIBLE : View.GONE);
                dayOfMonth.setVisibility(position == DebtReminders.MODE_MONTHLY ? View.VISIBLE : View.GONE);
                memberSpinner.setEnabled(position != DebtReminders.MODE_NONE);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        frequency.setSelection(config.mode);

        AlertDialog dialog = new ThemedMaterialAlertDialogBuilder(context)
                .setTitle(R.string.reminders_title)
                .setIcon(R.drawable.ic_notifications_black_24dp_daynight)
                .setView(view)
                .setNegativeButton(R.string.simple_cancel, null)
                .setPositiveButton(R.string.simple_ok, null)
                .setNeutralButton(R.string.reminders_test, null)
                .create();
        dialog.setOnShowListener(d -> {
            // test: show the notification now for the chosen member, without saving
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
                UserItem me = (UserItem) memberSpinner.getSelectedItem();
                if (me == null || me.getId() == NO_MEMBER) {
                    Toast.makeText(context, R.string.reminders_need_member, Toast.LENGTH_SHORT).show();
                    return;
                }
                DebtReminders.testNow(context, project.getId(), me.getId());
            });
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                int mode = frequency.getSelectedItemPosition();
                UserItem me = (UserItem) memberSpinner.getSelectedItem();
                if (mode != DebtReminders.MODE_NONE && (me == null || me.getId() == NO_MEMBER)) {
                    Toast.makeText(context, R.string.reminders_need_member, Toast.LENGTH_SHORT).show();
                    return;
                }
                DebtReminders.Config c = new DebtReminders.Config();
                c.mode = mode;
                c.memberId = me == null ? NO_MEMBER : me.getId();
                c.date = date.toString();
                c.dayOfWeek = dayOfWeek.getSelectedItemPosition() + 1;
                c.dayOfMonth = dayOfMonth.getSelectedItemPosition() + 1;
                c.lastFired = null;
                DebtReminders.save(context, project.getId(), c);
                Toast.makeText(context, mode == DebtReminders.MODE_NONE
                        ? R.string.reminders_removed : R.string.reminders_saved, Toast.LENGTH_SHORT).show();
                dialog.dismiss();
            });
        });
        dialog.show();
    }

    private void updateDateButton(MaterialButton button) {
        Date d = Date.from(date.atStartOfDay(ZoneId.systemDefault()).toInstant());
        button.setText(DateUtils.getDateFormat(context).format(d));
    }

    private ArrayAdapter<String> simpleAdapter(String[] values) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(context, android.R.layout.simple_spinner_item, values);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        return adapter;
    }
}
