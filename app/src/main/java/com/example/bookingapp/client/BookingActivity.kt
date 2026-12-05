package com.example.bookingapp.client

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.animation.AnimationUtils
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.bookingapp.R
import com.example.bookingapp.databinding.ActivityBookingBinding
import com.example.bookingapp.databinding.BookingStepDatetimeBinding
import com.example.bookingapp.databinding.BookingStepMasterBinding
import com.example.bookingapp.databinding.BookingStepServiceBinding
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.CompositeDateValidator
import com.google.android.material.datepicker.DateValidatorPointForward
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.snackbar.Snackbar
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class BookingActivity : AppCompatActivity() {
    private lateinit var binding: ActivityBookingBinding
    private val vm: BookingViewModel by viewModels()
    private lateinit var businessId: String
    private lateinit var bMaster:   BookingStepMasterBinding
    private lateinit var bService:  BookingStepServiceBinding
    private lateinit var bDatetime: BookingStepDatetimeBinding

    private lateinit var masterAdapter:   MasterBookingAdapter
    private lateinit var serviceAdapter:  ServiceBookingAdapter
    private lateinit var timeSlotAdapter: TimeSlotAdapter

    private var currentStep = 1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBookingBinding.inflate(layoutInflater)
        setContentView(binding.root)

        businessId = intent.getStringExtra("business_id") ?: ""

        inflateSteps()
        setupAdapters()
        setupButtons()
        setupServiceFilter()
        observeViewModel()

        vm.load(businessId)

        binding.stepContainer.addView(bMaster.root)
    }

    private fun inflateSteps() {
        bMaster   = BookingStepMasterBinding.inflate(layoutInflater, binding.stepContainer, false)
        bService  = BookingStepServiceBinding.inflate(layoutInflater, binding.stepContainer, false)
        bDatetime = BookingStepDatetimeBinding.inflate(layoutInflater, binding.stepContainer, false)
    }

    private fun setupAdapters() {
        masterAdapter = MasterBookingAdapter { master ->
            vm.selectMaster(master)
            masterAdapter.setSelected(master.uid)
        }
        bMaster.rvMasters.apply {
            layoutManager = LinearLayoutManager(this@BookingActivity)
            adapter = masterAdapter
        }

        serviceAdapter = ServiceBookingAdapter { service ->
            vm.selectService(service)
            serviceAdapter.setSelected(service.id)
        }
        bService.rvServices.apply {
            layoutManager = LinearLayoutManager(this@BookingActivity)
            adapter = serviceAdapter
        }

        timeSlotAdapter = TimeSlotAdapter { slot ->
            vm.selectTime(slot.time)
            timeSlotAdapter.setSelected(slot.time)
        }
        bDatetime.rvTimeSlots.apply {
            layoutManager = GridLayoutManager(this@BookingActivity, 4)
            adapter = timeSlotAdapter
        }
        bDatetime.cardPickDate.setOnClickListener { openDatePicker() }
    }

    private fun setupButtons() {
        binding.btnBack.setOnClickListener {
            if (currentStep > 1) goBack() else finish()
        }

        binding.btnNext.setOnClickListener {
            when (currentStep) {
                1 -> goForward(2)
                2 -> {
                    goForward(3)
                    vm.loadBusySlots()
                }
                3 -> vm.confirm(businessId)
            }
        }
    }

    private fun setupServiceFilter() {
        bService.chipGroupServiceFilter.setOnCheckedStateChangeListener { _, checkedIds ->
            val category = when (checkedIds.firstOrNull()) {
                bService.chipFilterHair.id   -> "hair"
                bService.chipFilterNails.id  -> "nails"
                bService.chipFilterBrows.id  -> "brows"
                bService.chipFilterMakeup.id -> "makeup"
                bService.chipFilterCare.id   -> "care"
                else                         -> "all"
            }
            vm.filterServices(category)
        }
    }

    private fun observeViewModel() {
        vm.masters.observe(this) { masterAdapter.submitList(it) }

        vm.services.observe(this) { list ->
            serviceAdapter.submitList(list)
            bService.tvNoServicesInCategory.visibility =
                if (list.isEmpty()) View.VISIBLE else View.GONE
        }
        vm.workDays.observe(this) { days ->
            val dayNames = mapOf(1 to "Пн", 2 to "Вт", 3 to "Ср",
                4 to "Чт", 5 to "Пт", 6 to "Сб", 7 to "Вс")
            val hint = days.sortedBy { it }
                .mapNotNull { dayNames[it] }
                .joinToString(", ")
            bDatetime.tvWorkDaysHint.text = "Работает: $hint"
        }

        vm.selectedMaster.observe(this) { master ->
            if (currentStep == 1) {
                val canNext = master != null
                binding.btnNext.isEnabled = canNext
                binding.btnNext.alpha     = if (canNext) 1f else 0.5f
            }
        }

        vm.selectedService.observe(this) { service ->
            if (currentStep == 2) {
                val canNext = service != null
                binding.btnNext.isEnabled = canNext
                binding.btnNext.alpha     = if (canNext) 1f else 0.5f

                if (service != null) {
                    val master = vm.selectedMaster.value
                    binding.tvSelectionSummary.visibility = View.VISIBLE
                    binding.tvSelectionSummary.text = "${master?.name ?: ""} • ${service.name}"
                }
            }
        }

        vm.timeSlots.observe(this) { slots ->
            timeSlotAdapter.submitSlots(slots)
            bDatetime.tvNoSlots.visibility =
                if (slots.isEmpty()) View.VISIBLE else View.GONE
        }

        vm.selectedTime.observe(this) { time ->
            if (currentStep == 3) {
                val canConfirm = time != null
                binding.btnNext.isEnabled = canConfirm
                binding.btnNext.alpha     = if (canConfirm) 1f else 0.5f

                if (time != null) {
                    val service = vm.selectedService.value
                    binding.tvSelectionSummary.text =
                        "${vm.selectedMaster.value?.name ?: ""} • ${service?.name ?: ""} • $time"
                }
            }
        }

        vm.isLoading.observe(this) { loading ->
            bDatetime.progressSlots.visibility =
                if (loading && currentStep == 3) View.VISIBLE else View.GONE
            if (currentStep == 3) {
                binding.btnNext.isEnabled = !loading && vm.selectedTime.value != null
            }
        }

        vm.event.observe(this) { event ->
            event ?: return@observe
            when (event) {
                is BookingViewModel.Event.BookingSuccess -> {
                    vm.consumeEvent()
                    startActivity(
                        Intent(this, BookingSuccessActivity::class.java).apply {
                            putExtra("service_name",    event.serviceName)
                            putExtra("master_name",     event.masterName)
                            putExtra("date_time",       event.dateTime)
                            putExtra("price",           event.price)
                            putExtra("chat_id",         event.chatId)
                            putExtra("master_uid",      event.masterUid)
                            putExtra("appointment_id",  event.appointmentId)
                            putExtra("date_time_ms",    event.dateTimeMs)
                        }
                    )
                    finish()
                }
                is BookingViewModel.Event.Error -> {
                    vm.consumeEvent()
                    Snackbar.make(binding.root, event.msg, Snackbar.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun openDatePicker() {
        val workDays = vm.workDays.value ?: listOf(1,2,3,4,5,6,7)

        val validators = listOf(
            DateValidatorPointForward.now(),
            DateValidatorWorkingDays(workDays)
        )
        val constraints = CalendarConstraints.Builder()
            .setStart(MaterialDatePicker.todayInUtcMilliseconds())
            .setValidator(CompositeDateValidator.allOf(validators))
            .build()

        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText("Выберите дату")
            .setCalendarConstraints(constraints)
            .build()

        picker.addOnPositiveButtonClickListener { utcMs ->
            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
            cal.timeInMillis = utcMs
            val year  = cal.get(Calendar.YEAR)
            val month = cal.get(Calendar.MONTH)
            val day   = cal.get(Calendar.DAY_OF_MONTH)
            val fmt = SimpleDateFormat("d MMMM yyyy, EEEE", Locale("ru"))
            val localCal = Calendar.getInstance().apply { set(year, month, day) }
            bDatetime.tvSelectedDate.text = fmt.format(localCal.time)

            vm.onDateSelected(year, month, day)
        }

        picker.show(supportFragmentManager, "date_picker")
    }

    private fun goForward(step: Int) {
        val outAnim = AnimationUtils.loadAnimation(this, R.anim.slide_out_left)
        val inAnim  = AnimationUtils.loadAnimation(this, R.anim.slide_in_right)

        val currentView = currentStepView()
        val nextView    = stepViewFor(step)

        currentView.startAnimation(outAnim)
        outAnim.setAnimationListener(object : android.view.animation.Animation.AnimationListener {
            override fun onAnimationStart(a: android.view.animation.Animation?) {}
            override fun onAnimationRepeat(a: android.view.animation.Animation?) {}
            override fun onAnimationEnd(a: android.view.animation.Animation?) {
                binding.stepContainer.removeAllViews()
                binding.stepContainer.addView(nextView)
                nextView.startAnimation(inAnim)
            }
        })

        currentStep = step
        updateStepIndicator()
        updateBottomBar()
    }

    private fun goBack() {
        val step = currentStep - 1
        val outAnim = AnimationUtils.loadAnimation(this, R.anim.slide_out_right)
        val inAnim  = AnimationUtils.loadAnimation(this, R.anim.slide_in_left)

        val currentView = currentStepView()
        val prevView    = stepViewFor(step)

        currentView.startAnimation(outAnim)
        outAnim.setAnimationListener(object : android.view.animation.Animation.AnimationListener {
            override fun onAnimationStart(a: android.view.animation.Animation?) {}
            override fun onAnimationRepeat(a: android.view.animation.Animation?) {}
            override fun onAnimationEnd(a: android.view.animation.Animation?) {
                binding.stepContainer.removeAllViews()
                binding.stepContainer.addView(prevView)
                prevView.startAnimation(inAnim)
            }
        })

        currentStep = step
        updateStepIndicator()
        updateBottomBar()
    }

    private fun currentStepView(): View = when (currentStep) {
        1    -> bMaster.root
        2    -> bService.root
        else -> bDatetime.root
    }

    private fun stepViewFor(step: Int): View = when (step) {
        1    -> bMaster.root
        2    -> bService.root
        else -> bDatetime.root
    }

    private fun updateStepIndicator() {
        val steps = listOf(binding.tvStep1, binding.tvStep2, binding.tvStep3)
        val lines = listOf(binding.lineStep1, binding.lineStep2)
        val labels = listOf(binding.tvLabel1, binding.tvLabel2, binding.tvLabel3)

        steps.forEachIndexed { i, tv ->
            val stepNum = i + 1
            when {
                stepNum < currentStep -> {
                    tv.setBackgroundResource(R.drawable.bg_step_done)
                    tv.text = "✓"
                    tv.setTextColor(0xFFFFFFFF.toInt())
                }
                stepNum == currentStep -> {
                    tv.setBackgroundResource(R.drawable.bg_step_active)
                    tv.text = stepNum.toString()
                    tv.setTextColor(0xFFFFFFFF.toInt())
                }
                else -> {
                    tv.setBackgroundResource(R.drawable.bg_step_inactive)
                    tv.text = stepNum.toString()
                    tv.setTextColor(0xFF94A3B8.toInt())
                }
            }
        }

        lines.forEachIndexed { i, line ->
            line.setBackgroundColor(
                if (i + 1 < currentStep) 0xFF6366F1.toInt() else 0xFF2E2E45.toInt()
            )
        }

        labels.forEachIndexed { i, tv ->
            tv.setTextColor(
                if (i + 1 == currentStep) 0xFF6366F1.toInt() else 0xFF475569.toInt()
            )
        }
    }

    private fun updateBottomBar() {
        // Reset button state
        binding.btnNext.isEnabled = false
        binding.btnNext.alpha     = 0.5f

        when (currentStep) {
            1 -> {
                binding.btnNext.text = "Выбрать услугу"
                binding.tvSelectionSummary.visibility = View.GONE
                // Re-check if master already selected
                val canNext = vm.selectedMaster.value != null
                binding.btnNext.isEnabled = canNext
                binding.btnNext.alpha     = if (canNext) 1f else 0.5f
            }
            2 -> {
                binding.btnNext.text = "Выбрать время"
                val master = vm.selectedMaster.value
                binding.tvSelectionSummary.visibility = View.VISIBLE
                binding.tvSelectionSummary.text = "Мастер: ${master?.name ?: ""}"
                val canNext = vm.selectedService.value != null
                binding.btnNext.isEnabled = canNext
                binding.btnNext.alpha     = if (canNext) 1f else 0.5f
            }
            3 -> {
                binding.btnNext.text = "Подтвердить запись"
                val master  = vm.selectedMaster.value
                val service = vm.selectedService.value
                binding.tvSelectionSummary.visibility = View.VISIBLE
                binding.tvSelectionSummary.text =
                    "${master?.name ?: ""} • ${service?.name ?: ""} • ${service?.price?.toInt() ?: 0} ₸"
                val canNext = vm.selectedTime.value != null
                binding.btnNext.isEnabled = canNext
                binding.btnNext.alpha     = if (canNext) 1f else 0.5f
            }
        }
    }
}
