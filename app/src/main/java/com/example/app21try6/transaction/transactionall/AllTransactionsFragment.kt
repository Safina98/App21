package com.example.app21try6.transaction.transactionall

import android.app.AlertDialog
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.DatePicker
import android.widget.ImageView
import androidx.activity.OnBackPressedCallback
import androidx.annotation.RequiresApi
import androidx.appcompat.widget.SearchView
import androidx.core.content.ContextCompat
import androidx.databinding.DataBindingUtil
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.app21try6.R
import com.example.app21try6.databinding.FragmentAllTransactionsBinding
import com.example.app21try6.transaction.transactiondetail.TransactionDetailFragment
import com.example.app21try6.utils.PaginationScrollListener
import com.google.android.material.datepicker.MaterialDatePicker
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

class AllTransactionsFragment : Fragment() {
    private lateinit var binding: FragmentAllTransactionsBinding
    private val viewModel  : AllTransactionViewModel by activityViewModels { AllTransactionViewModel.Factory }
    @RequiresApi(Build.VERSION_CODES.O)
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        binding = DataBindingUtil.inflate(inflater,R.layout.fragment_all_transactions,container,false)
        // Inflate the layout for this fragment
        binding.lifecycleOwner = this
        binding.viewModel = viewModel
        val nightModeFlags = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val img =  requireActivity().findViewById<ImageView>(R.id.delete_image)
        img.visibility = View.GONE
        //////////////////////////////////Custom Back Pressed////////////////////////////////////////////
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // If edit fragment is in back stack, pop it first
                if (childFragmentManager.backStackEntryCount > 0) {
                    childFragmentManager.popBackStack()
                    return
                }
                // Your existing logic
                if (binding.transactionDetailFragmentContainer?.visibility == View.VISIBLE
                    && viewModel.selectedTransSum.value != null) {
                    viewModel.getSelectedTransSumId(null)
                    return
                } else {
                    Log.i("CustomBackProbs", "else condition met")
                    isEnabled = false
                    requireActivity().onBackPressed()
                }
            }
        })

        val adapter = AllTransactionAdapter(
            AllTransClickListener {transaction->
                if (binding.transactionDetailFragmentContainer != null) {
                    val bundle = Bundle().apply {
                        putLong("id", transaction.tSCloudId)
                    }
                    val transactionDetailFragment = TransactionDetailFragment().apply {
                        arguments = bundle
                    }
                    childFragmentManager.beginTransaction()
                        .replace(binding.transactionDetailFragmentContainer!!.id, transactionDetailFragment)
                        .commit()
                    //for toggle color
                    viewModel.getSelectedTransSumId(transaction.tSCloudId)

                } else {
                    viewModel.onNavigatetoTransDetail(transaction.tSCloudId)
                }

            },
            CheckBoxListenerTransAll { view, stok -> },
            null
        )

        val adapterSpinnerTransAll = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line,getResources().getStringArray(R.array.spinner_all_trans) )
        binding.spinnerD.adapter = adapterSpinnerTransAll
        binding.recyclerViewAllTrans.adapter = adapter
        viewModel.setUiMode(nightModeFlags)
        viewModel.allTransactionSummary.observe(viewLifecycleOwner){
            it?.let {
                adapter.submitList(it)
                //adapter.notifyDataSetChanged()
            }
        }

        binding.spinnerD.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>, view: View?, position: Int, id: Long) {
                val selectedItem = parent.getItemAtPosition(position).toString()
                viewModel.setSelectedSpinner(selectedItem)
            }
            override fun onNothingSelected(parent: AdapterView<*>) {
            }
        }
        viewModel.selectedSpinner.observe(viewLifecycleOwner){
            it?.let {

            }
        }
        //limit selected data on recylerview
        binding.recyclerViewAllTrans.addOnScrollListener(
            PaginationScrollListener { viewModel.loadMoreData() }
        )

        viewModel.selectedTransSum.observe(viewLifecycleOwner){
            if (it==null) {
                binding.transactionDetailFragmentContainer?.visibility = View.INVISIBLE
            }else{
                binding.transactionDetailFragmentContainer?.visibility = View.VISIBLE
            }
            adapter.selectedItemId = it  // Pass the selected ID to the adapter
            adapter.notifyDataSetChanged()
        }
        binding.searchAllTrans.setQueryHint("Search here...");
        binding.searchAllTrans.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                return true
            }
            override fun onQueryTextChange(newText: String?): Boolean {
                // Update the filter with the new search query
                viewModel.filterData(newText)
                return true
            }
        })
        viewModel.isStartDatePickerClicked.observe(viewLifecycleOwner) {
           if (it==true){
              // showDatePickerDialog()
               showDateRangePicker()
               viewModel.onStartDatePickerClicked()
           }
        }

        viewModel.selectedStartDate.observe(viewLifecycleOwner) {}
        viewModel.selectedEndDate.observe(viewLifecycleOwner) {}

        viewModel.navigateToTransDetail.observe(viewLifecycleOwner){
            it?.let {
                this.findNavController().navigate(AllTransactionsFragmentDirections.actionAllTransactionsFragmentToTransactionDetailFragment(it))
                viewModel.onNavigatedToTransDetail()
            }
        }
        return binding.root

    }

    private fun showDatePickerDialog() {
        //clearSearchQuery()
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.pop_up_date_picker, null)
        val datePickerStart = dialogView.findViewById<DatePicker>(R.id.datePickerStart)
        val datePickerEnd = dialogView.findViewById<DatePicker>(R.id.datePickerEnd)
        val dialog = AlertDialog.Builder(requireContext())
            .setTitle("Select Date Range")
            .setView(dialogView)
            .setPositiveButton("OK") { _, _ ->
                val startYear = datePickerStart.year
                val startMonth = datePickerStart.month
                val startDay = datePickerStart.dayOfMonth
                val endYear = datePickerEnd.year
                val endMonth = datePickerEnd.month
                val endDay = datePickerEnd.dayOfMonth

                val startDate = Calendar.getInstance().apply {
                    set(startYear, startMonth, startDay, 0, 0, 1) // Set time to start of the day
                    set(Calendar.MILLISECOND, 0)
                }.time

                val endDate = Calendar.getInstance().apply {
                    set(endYear, endMonth, endDay, 23, 59, 58) // Set time to end of the day
                    set(Calendar.MILLISECOND, 999)
                }.time

                viewModel.updateDateRangeString(startDate,endDate)
                viewModel.setStartAndEndDateRange(startDate,endDate)
                viewModel.updateRv5()

                // viewModel.setEndDateRange(endDate)
            }
            .setNegativeButton("Cancel", null)
            .create()
        dialog.setOnDismissListener {

        }

        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(ContextCompat.getColor(requireContext(), R.color.dialogbtncolor))
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(ContextCompat.getColor(requireContext(), R.color.dialogbtncolor))
    }
    private fun showDateRangePicker() {
        val builder = MaterialDatePicker.Builder.dateRangePicker()
            .setTitleText("Select date range")

        // Pre-select the current range, if there is one
        val currentStart = viewModel.selectedStartDate.value
        val currentEnd = viewModel.selectedEndDate.value
        if (currentStart != null && currentEnd != null) {
            builder.setSelection(
                androidx.core.util.Pair(
                    localToUtcMillis(currentStart),
                    localToUtcMillis(currentEnd)
                )
            )
        }

        val picker = builder.build()

        picker.addOnPositiveButtonClickListener { selection ->
            val startUtc = selection.first
            val endUtc = selection.second
            viewModel.setStartAndEndDateRange(
                utcMillisToLocalDate(startUtc, endOfDay = false),
                utcMillisToLocalDate(endUtc, endOfDay = true)
            )
            viewModel.updateDateRangeString(utcMillisToLocalDate(startUtc, endOfDay = false),
                utcMillisToLocalDate(endUtc, endOfDay = true))
            viewModel.updateRv5()
        }

        picker.show(childFragmentManager, "date_range_picker")
    }

    // The picker returns midnight UTC for the chosen day.
// Rebuild it in the device timezone so the day doesn't shift.
    private fun utcMillisToLocalDate(utcMillis: Long, endOfDay: Boolean): Date {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("Asia/Makassar")).apply { timeInMillis = utcMillis }
        return Calendar.getInstance().apply {
            clear()
            set(
                utc.get(Calendar.YEAR),
                utc.get(Calendar.MONTH),
                utc.get(Calendar.DAY_OF_MONTH),
                if (endOfDay) 23 else 0,
                if (endOfDay) 59 else 0,
                if (endOfDay) 59 else 0
            )
        }.time
    }

    // Reverse direction, for pre-selecting the existing range
    private fun localToUtcMillis(date: Date): Long {
        val local = Calendar.getInstance().apply { time = date }
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
    }
    @RequiresApi(Build.VERSION_CODES.O)
    override fun onResume() {
        super.onResume()
        val startDate = viewModel.selectedStartDate.value
        val endDate = viewModel.selectedEndDate.value
        if (startDate==null){
            viewModel.setSelectedSpinner("Bulan Ini")
        }
    }
    override fun onPause() {
       // viewModel.cancelJob()
        super.onPause()
    }
}