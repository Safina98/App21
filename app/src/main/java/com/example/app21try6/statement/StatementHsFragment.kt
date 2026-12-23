package com.example.app21try6.statement

import android.app.AlertDialog
import android.os.Bundle
import android.text.InputType
import android.util.Log
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.widget.SearchView
import androidx.core.content.ContextCompat
import androidx.databinding.DataBindingUtil
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.app21try6.R
import com.example.app21try6.database.tables.CustomerTable
import com.example.app21try6.database.VendibleDatabase
import com.example.app21try6.database.repositories.DiscountRepository
import com.example.app21try6.database.repositories.ExpensesRepository
import com.example.app21try6.database.repositories.TransactionsRepository
import com.example.app21try6.databinding.FragmentStatementHsBinding
import com.example.app21try6.databinding.PopUpDiscBinding
import com.example.app21try6.databinding.PopUpUpdateProductDialogBinding
import com.example.app21try6.utils.DialogUtils


class StatementHsFragment : Fragment() {
    private lateinit var binding: FragmentStatementHsBinding
    private lateinit var viewModel: StatementHSViewModel
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        // Inflate the layout for this fragment
        binding =DataBindingUtil.inflate(inflater,R.layout.fragment_statement_hs,container,false)
        val application= requireNotNull(this.activity).application

        val discountRepo= DiscountRepository(application)
        val expensesRepository= ExpensesRepository(application)
        val viewModelFactory = StatementHSViewModelFactory(application, discountRepo,expensesRepository)

        viewModel = ViewModelProvider(this,viewModelFactory).get(StatementHSViewModel::class.java)
        binding.viewModel=viewModel
        val adapter = DiscountAdapter(
            DiscountListener {
                showDiscountDialog(it)
            }, DiscountLongListener {
            },
            DiscountDelListener {
                DialogUtils.showDeleteDialog(requireContext(), viewModel, it, { vm, item -> (vm as StatementHSViewModel).deleteDiscountTable(it.id!!) })
            })

        binding.btnAddDiscount.setOnClickListener {
            showDiscountDialog(null)
        }

        val dividerItemDecoration = DividerItemDecoration(context, LinearLayoutManager.VERTICAL)
        binding.rvDisc.adapter = adapter
       // binding.rvCust.adapter=adapterCustomer
        binding.rvDisc.addItemDecoration(dividerItemDecoration)

        viewModel.allDiscountFromDB.observe(viewLifecycleOwner, Observer {
            adapter.submitList(it)
            adapter.notifyDataSetChanged()
        })


        return binding.root
    }

    private fun showDiscountDialog(discountTable: DiscountAdapterModel?) {
        // Inflate the layout using data binding
        val spinnerItems = resources.getStringArray(R.array.disc_Tipe)
        val binding: PopUpDiscBinding = DataBindingUtil.inflate(LayoutInflater.from(requireContext()),
            R.layout.pop_up_disc, // Replace with your dialog layout file
            null,
            false
        )
        binding.textDiscValue.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        binding.textDiscQty.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        // Create the dialog using AlertDialog.Builder
        if (discountTable!=null){
            binding.textDiscName.setText( discountTable.discountName)
            binding.textDiscValue.setText( discountTable.discountValue.toString())
            binding.textDiscQty.setText( discountTable.minimumQty.toString())
            binding.textCustLoc.setText( discountTable.custLocation ?: "")
            val position = spinnerItems.indexOf(discountTable.discountType)
            binding.spinnerM.setSelection(position)
        }
        val dialogBuilder = AlertDialog.Builder(requireContext())
            .setView(binding.root)
            .setTitle("Enter Discount Details")
            .setPositiveButton("OK") { dialog, _ ->
                // Get values from the input fields
                val discName = binding.textDiscName.text.toString().uppercase().trim()
                val discValue = binding.textDiscValue.text.toString().trim().toDoubleOrNull()
                val discMinQty = binding.textDiscQty.text.toString().trim().toDoubleOrNull()
                val selectedDiscType = binding.spinnerM.selectedItem.toString().trim()
                val custLocation = binding.textCustLoc.text.toString().uppercase().trim()
                if (discountTable==null){
                    viewModel.insertDiscount(discValue ?: 0.0,discName,discMinQty,selectedDiscType,custLocation)
                }else{
                    viewModel.updateDiscount(discountTable.id!!,discValue ?: 0.0,discName,discMinQty,selectedDiscType,custLocation)
                }
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ ->
                dialog.dismiss()
            }
        // Show the dialog
        val dialog = dialogBuilder.create()
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(ContextCompat.getColor(requireContext(), R.color.dialogbtncolor))
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(ContextCompat.getColor(requireContext(), R.color.dialogbtncolor))
    }
}