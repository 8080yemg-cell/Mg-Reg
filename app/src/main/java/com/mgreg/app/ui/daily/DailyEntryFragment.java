package com.mgreg.app.ui.daily;

import android.Manifest;
import android.app.AlarmManager;
import android.app.DatePickerDialog;
import android.app.PendingIntent;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.mgreg.app.R;
import com.mgreg.app.receiver.ReminderReceiver;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class DailyEntryFragment extends Fragment {

    public static final String EXTRA_REMINDER_ID = "extra_reminder_id";
    public static final String EXTRA_REMINDER_TITLE = "extra_reminder_title";
    public static final String EXTRA_REMINDER_NOTE = "extra_reminder_note";
    public static final String EXTRA_REMINDER_AMOUNT = "extra_reminder_amount";

    public static class SubItem {
        public final String id;
        public String title;
        public double amount;

        public SubItem(String id, String title, double amount) {
            this.id = id;
            this.title = title;
            this.amount = amount;
        }
    }

    public static class ReminderItem {
        public final String id;
        public final int requestCode;
        public long triggerAtMillis;
        public String label;
        public boolean enabled;

        public ReminderItem(String id, int requestCode, long triggerAtMillis, String label, boolean enabled) {
            this.id = id;
            this.requestCode = requestCode;
            this.triggerAtMillis = triggerAtMillis;
            this.label = label;
            this.enabled = enabled;
        }
    }

    private EditText etTitle;
    private EditText etAmount;
    private EditText etNotes;
    private RadioGroup rgType;
    private RadioButton rbIncome;
    private RadioButton rbExpense;
    private Spinner spCategory;
    private Button btnPickDate;
    private TextView tvSelectedDate;
    private TextView tvRunningBalance;
    private Button btnAddSubItem;
    private Button btnAddReminder;
    private Button btnSaveEntry;
    private Button btnClearEntry;

    private RecyclerView rvSubItems;
    private RecyclerView rvReminders;

    private SubItemAdapter subItemAdapter;
    private ReminderAdapter reminderAdapter;

    private final List<SubItem> subItems = new ArrayList<>();
    private final List<ReminderItem> reminders = new ArrayList<>();
    private final Calendar selectedCalendar = Calendar.getInstance();

    private double openingBalance = 0.0;
    private ReminderItem pendingReminderToSchedule = null;

    private final SimpleDateFormat dateFormat =
            new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    if (pendingReminderToSchedule != null) {
                        scheduleAlarmInternal(pendingReminderToSchedule);
                        pendingReminderToSchedule = null;
                    }
                } else {
                    Toast.makeText(requireContext(),
                            "لم يتم منح إذن الإشعارات؛ سيتم حفظ التذكير محلياً دون إشعار ظاهر.",
                            Toast.LENGTH_LONG).show();
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_daily_entry, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        bindViews(view);
        setupCategorySpinner();
        setupRecyclerViews();
        updateDateLabel();
        recalculateBalance();
        setupListeners();
    }

    private void bindViews(View view) {
        etTitle = view.findViewById(R.id.etTitle);
        etAmount = view.findViewById(R.id.etAmount);
        etNotes = view.findViewById(R.id.etNotes);
        rgType = view.findViewById(R.id.rgType);
        rbIncome = view.findViewById(R.id.rbIncome);
        rbExpense = view.findViewById(R.id.rbExpense);
        spCategory = view.findViewById(R.id.spCategory);
        btnPickDate = view.findViewById(R.id.btnPickDate);
        tvSelectedDate = view.findViewById(R.id.tvSelectedDate);
        tvRunningBalance = view.findViewById(R.id.tvRunningBalance);
        btnAddSubItem = view.findViewById(R.id.btnAddSubItem);
        btnAddReminder = view.findViewById(R.id.btnAddReminder);
        btnSaveEntry = view.findViewById(R.id.btnSaveEntry);
        btnClearEntry = view.findViewById(R.id.btnClearEntry);
        rvSubItems = view.findViewById(R.id.rvSubItems);
        rvReminders = view.findViewById(R.id.rvReminders);
    }

    private void setupCategorySpinner() {
        String[] categories = new String[]{
                "عام",
                "مبيعات / إيرادات",
                "مشتريات / مخزون",
                "نقل وشحن",
                "طاقة وكهرباء",
                "صيانة وتشغيل",
                "التزامات ومواعيد"
        };
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_spinner_item,
                categories
        );
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spCategory.setAdapter(adapter);
    }

    private void setupRecyclerViews() {
        rvSubItems.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvSubItems.setNestedScrollingEnabled(false);
        subItemAdapter = new SubItemAdapter(subItems, new SubItemAdapter.Listener() {
            @Override
            public void onEdit(int position, SubItem item) {
                showSubItemDialog(position, item);
            }

            @Override
            public void onDelete(int position, SubItem item) {
                subItems.remove(position);
                subItemAdapter.notifyItemRemoved(position);
                recalculateBalance();
            }
        });
        rvSubItems.setAdapter(subItemAdapter);

        rvReminders.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvReminders.setNestedScrollingEnabled(false);
        reminderAdapter = new ReminderAdapter(reminders, new ReminderAdapter.Listener() {
            @Override
            public void onToggle(int position, ReminderItem item, boolean enabled) {
                item.enabled = enabled;
                if (enabled) {
                    scheduleReminderWithPermissionCheck(item);
                } else {
                    cancelAlarm(item);
                }
                reminderAdapter.notifyItemChanged(position);
            }

            @Override
            public void onDelete(int position, ReminderItem item) {
                cancelAlarm(item);
                reminders.remove(position);
                reminderAdapter.notifyItemRemoved(position);
            }
        });
        rvReminders.setAdapter(reminderAdapter);
    }

    private void setupListeners() {
        btnPickDate.setOnClickListener(v -> showDatePicker());
        tvSelectedDate.setOnClickListener(v -> showDatePicker());

        rgType.setOnCheckedChangeListener((group, checkedId) -> recalculateBalance());

        etAmount.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                recalculateBalance();
            }

            @Override
            public void afterTextChanged(android.text.Editable s) { }
        });

        btnAddSubItem.setOnClickListener(v -> showSubItemDialog(-1, null));
        btnAddReminder.setOnClickListener(v -> showReminderDateTimePicker());
        btnSaveEntry.setOnClickListener(v -> saveEntry());
        btnClearEntry.setOnClickListener(v -> clearForm());
    }

    private void showDatePicker() {
        int year = selectedCalendar.get(Calendar.YEAR);
        int month = selectedCalendar.get(Calendar.MONTH);
        int day = selectedCalendar.get(Calendar.DAY_OF_MONTH);

        DatePickerDialog dialog = new DatePickerDialog(
                requireContext(),
                (view, selectedYear, selectedMonth, selectedDay) -> {
                    selectedCalendar.set(Calendar.YEAR, selectedYear);
                    selectedCalendar.set(Calendar.MONTH, selectedMonth);
                    selectedCalendar.set(Calendar.DAY_OF_MONTH, selectedDay);
                    updateDateLabel();
                },
                year,
                month,
                day
        );
        dialog.show();
    }

    private void updateDateLabel() {
        tvSelectedDate.setText(dateFormat.format(selectedCalendar.getTime()));
    }

    private void showSubItemDialog(int editPosition, @Nullable SubItem existing) {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        builder.setTitle(existing == null ? "إضافة بند فرعي" : "تعديل البند الفرعي");

        View dialogView = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_sub_item, null, false);
        EditText etSubTitle = dialogView.findViewById(R.id.etSubTitle);
        EditText etSubAmount = dialogView.findViewById(R.id.etSubAmount);

        if (existing != null) {
            etSubTitle.setText(existing.title);
            etSubAmount.setText(String.valueOf(existing.amount));
        }

        builder.setView(dialogView);
        builder.setPositiveButton("حفظ", (d, which) -> {
            String title = etSubTitle.getText().toString().trim();
            String amountStr = etSubAmount.getText().toString().trim();

            if (TextUtils.isEmpty(title)) {
                Toast.makeText(requireContext(), "يرجى إدخال وصف البند", Toast.LENGTH_SHORT).show();
                return;
            }

            double amount = parseDoubleSafe(amountStr);
            if (existing == null) {
                subItems.add(new SubItem(UUID.randomUUID().toString(), title, amount));
                subItemAdapter.notifyItemInserted(subItems.size() - 1);
            } else {
                existing.title = title;
                existing.amount = amount;
                subItemAdapter.notifyItemChanged(editPosition);
            }
            recalculateBalance();
        });
        builder.setNegativeButton("إلغاء", null);
        builder.show();
    }

    private void showReminderDateTimePicker() {
        Calendar now = Calendar.getInstance();
        Calendar pickerCal = (Calendar) selectedCalendar.clone();
        pickerCal.set(Calendar.HOUR_OF_DAY, now.get(Calendar.HOUR_OF_DAY));
        pickerCal.set(Calendar.MINUTE, now.get(Calendar.MINUTE));

        DatePickerDialog dateDialog = new DatePickerDialog(
                requireContext(),
                (view, year, month, dayOfMonth) -> {
                    pickerCal.set(Calendar.YEAR, year);
                    pickerCal.set(Calendar.MONTH, month);
                    pickerCal.set(Calendar.DAY_OF_MONTH, dayOfMonth);

                    TimePickerDialog timeDialog = new TimePickerDialog(
                            requireContext(),
                            (timeView, hourOfDay, minute) -> {
                                pickerCal.set(Calendar.HOUR_OF_DAY, hourOfDay);
                                pickerCal.set(Calendar.MINUTE, minute);
                                pickerCal.set(Calendar.SECOND, 0);
                                pickerCal.set(Calendar.MILLISECOND, 0);

                                promptReminderLabel(pickerCal.getTimeInMillis());
                            },
                            pickerCal.get(Calendar.HOUR_OF_DAY),
                            pickerCal.get(Calendar.MINUTE),
                            false
                    );
                    timeDialog.show();
                },
                pickerCal.get(Calendar.YEAR),
                pickerCal.get(Calendar.MONTH),
                pickerCal.get(Calendar.DAY_OF_MONTH)
        );
        dateDialog.show();
    }

    private void promptReminderLabel(long triggerAtMillis) {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        builder.setTitle("تفاصيل التذكير");

        final EditText input = new EditText(requireContext());
        input.setHint("مثال: متابعة دفعة / مراجعة القيد");
        String defaultTitle = etTitle.getText().toString().trim();
        if (!TextUtils.isEmpty(defaultTitle)) {
            input.setText(defaultTitle);
        }
        builder.setView(input);

        builder.setPositiveButton("إضافة", (dialog, which) -> {
            String label = input.getText().toString().trim();
            if (TextUtils.isEmpty(label)) {
                label = "تذكير قيد يومي";
            }

            int reqCode = (int) ((System.currentTimeMillis() % 1000000) + reminders.size());
            ReminderItem item = new ReminderItem(
                    UUID.randomUUID().toString(),
                    reqCode,
                    triggerAtMillis,
                    label,
                    true
            );
            reminders.add(item);
            reminderAdapter.notifyItemInserted(reminders.size() - 1);
            scheduleReminderWithPermissionCheck(item);
        });
        builder.setNegativeButton("إلغاء", null);
        builder.show();
    }

    private void scheduleReminderWithPermissionCheck(ReminderItem item) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                pendingReminderToSchedule = item;
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
                return;
            }
        }
        scheduleAlarmInternal(item);
    }

    private void scheduleAlarmInternal(ReminderItem item) {
        Context context = getContext();
        if (context == null) return;

        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) return;

        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.putExtra(EXTRA_REMINDER_ID, item.id);
        intent.putExtra(EXTRA_REMINDER_TITLE, item.label);
        intent.putExtra(EXTRA_REMINDER_NOTE, etNotes.getText().toString().trim());
        intent.putExtra(EXTRA_REMINDER_AMOUNT, getSignedEntryAmount());

        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                item.requestCode,
                intent,
                flags
        );

        long triggerAt = item.triggerAtMillis;
        if (triggerAt <= System.currentTimeMillis()) {
            triggerAt = System.currentTimeMillis() + 5000L;
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            triggerAt,
                            pendingIntent
                    );
                } else {
                    alarmManager.setAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            triggerAt,
                            pendingIntent
                    );
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAt,
                        pendingIntent
                );
            } else {
                alarmManager.setExact(
                        AlarmManager.RTC_WAKEUP,
                        triggerAt,
                        pendingIntent
                );
            }
        } catch (SecurityException ex) {
            alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent
            );
        }
    }

    private void cancelAlarm(ReminderItem item) {
        Context context = getContext();
        if (context == null) return;

        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) return;

        Intent intent = new Intent(context, ReminderReceiver.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                item.requestCode,
                intent,
                flags
        );
        alarmManager.cancel(pendingIntent);
    }

    private double getSignedEntryAmount() {
        double mainAmount = parseDoubleSafe(etAmount.getText().toString().trim());
        double subTotal = 0.0;
        for (SubItem sub : subItems) {
            subTotal += sub.amount;
        }
        double total = mainAmount + subTotal;
        boolean isExpense = rbExpense != null && rbExpense.isChecked();
        return isExpense ? -total : total;
    }

    private void recalculateBalance() {
        double updatedBalance = openingBalance + getSignedEntryAmount();
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.getDefault());
        nf.setMinimumFractionDigits(2);
        nf.setMaximumFractionDigits(2);
        tvRunningBalance.setText("الرصيد الجاري: " + nf.format(updatedBalance));
    }

    private void saveEntry() {
        String title = etTitle.getText().toString().trim();
        if (TextUtils.isEmpty(title)) {
            etTitle.setError("مطلوب إدخال عنوان المعاملة");
            etTitle.requestFocus();
            return;
        }

        double signedAmount = getSignedEntryAmount();
        openingBalance += signedAmount;
        recalculateBalance();

        Toast.makeText(
                requireContext(),
                "تم حفظ القيد بتاريخ " + tvSelectedDate.getText()
                        + " (التذكيرات النشطة: " + countEnabledReminders() + ")",
                Toast.LENGTH_SHORT
        ).show();
    }

    private int countEnabledReminders() {
        int count = 0;
        for (ReminderItem r : reminders) {
            if (r.enabled) count++;
        }
        return count;
    }

    private void clearForm() {
        etTitle.setText("");
        etAmount.setText("");
        etNotes.setText("");
        if (rbIncome != null) rbIncome.setChecked(true);
        if (spCategory != null && spCategory.getCount() > 0) spCategory.setSelection(0);

        selectedCalendar.setTime(new Date());
        updateDateLabel();

        subItems.clear();
        subItemAdapter.notifyDataSetChanged();

        for (ReminderItem r : reminders) {
            cancelAlarm(r);
        }
        reminders.clear();
        reminderAdapter.notifyDataSetChanged();

        recalculateBalance();
    }

    private double parseDoubleSafe(String raw) {
        if (TextUtils.isEmpty(raw)) return 0.0;
        try {
            return Double.parseDouble(raw);
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    private static class SubItemAdapter extends RecyclerView.Adapter<SubItemAdapter.VH> {
        interface Listener {
            void onEdit(int position, SubItem item);
            void onDelete(int position, SubItem item);
        }

        private final List<SubItem> items;
        private final Listener listener;

        SubItemAdapter(List<SubItem> items, Listener listener) {
            this.items = items;
            this.listener = listener;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_sub_entry, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            SubItem item = items.get(position);
            holder.tvTitle.setText(item.title);
            holder.tvAmount.setText(String.format(Locale.getDefault(), "%.2f", item.amount));
            holder.itemView.setOnClickListener(v ->
                    listener.onEdit(holder.getAdapterPosition(), item));
            holder.btnDelete.setOnClickListener(v ->
                    listener.onDelete(holder.getAdapterPosition(), item));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            final TextView tvTitle;
            final TextView tvAmount;
            final Button btnDelete;

            VH(@NonNull View itemView) {
                super(itemView);
                tvTitle = itemView.findViewById(R.id.tvSubItemTitle);
                tvAmount = itemView.findViewById(R.id.tvSubItemAmount);
                btnDelete = itemView.findViewById(R.id.btnDeleteSubItem);
            }
        }
    }

    private static class ReminderAdapter extends RecyclerView.Adapter<ReminderAdapter.VH> {
        interface Listener {
            void onToggle(int position, ReminderItem item, boolean enabled);
            void onDelete(int position, ReminderItem item);
        }

        private final List<ReminderItem> items;
        private final Listener listener;
        private final SimpleDateFormat fmt =
                new SimpleDateFormat("yyyy-MM-dd  HH:mm", Locale.getDefault());

        ReminderAdapter(List<ReminderItem> items, Listener listener) {
            this.items = items;
            this.listener = listener;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_reminder_entry, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            ReminderItem item = items.get(position);
            holder.tvLabel.setText(item.label);
            holder.tvTime.setText(fmt.format(new Date(item.triggerAtMillis)));

            holder.swEnabled.setOnCheckedChangeListener(null);
            holder.swEnabled.setChecked(item.enabled);
            holder.swEnabled.setOnCheckedChangeListener((buttonView, isChecked) ->
                    listener.onToggle(holder.getAdapterPosition(), item, isChecked));

            holder.btnDelete.setOnClickListener(v ->
                    listener.onDelete(holder.getAdapterPosition(), item));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            final TextView tvLabel;
            final TextView tvTime;
            final Switch swEnabled;
            final Button btnDelete;

            VH(@NonNull View itemView) {
                super(itemView);
                tvLabel = itemView.findViewById(R.id.tvReminderLabel);
                tvTime = itemView.findViewById(R.id.tvReminderTime);
                swEnabled = itemView.findViewById(R.id.swReminderEnabled);
                btnDelete = itemView.findViewById(R.id.btnDeleteReminder);
            }
        }
    }
}
