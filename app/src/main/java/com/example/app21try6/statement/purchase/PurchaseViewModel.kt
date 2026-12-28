package com.example.app21try6.statement.purchase

import android.app.Application
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.*
import androidx.lifecycle.viewModelScope
import com.example.app21try6.Constants
import com.example.app21try6.database.models.PaymentModel
import com.example.app21try6.database.models.SubWithPriceModel
import com.example.app21try6.database.repositories.ExpensesRepository
import com.example.app21try6.database.repositories.LogsRepository
import com.example.app21try6.database.repositories.StockRepositories
import com.example.app21try6.database.tables.ExpenseCategory
import com.example.app21try6.database.tables.Expenses
import com.example.app21try6.database.tables.InventoryPurchase
import com.example.app21try6.database.tables.PurchaseDiscount
import com.example.app21try6.formatRupiah
import com.example.app21try6.getMonthNumber
import com.example.app21try6.statement.DiscountAdapterModel
import com.example.app21try6.stock.brandstock.CategoryModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.collections.any
import kotlin.collections.orEmpty
import kotlin.onFailure

val tagp="PURCHASEPROBS"
@RequiresApi(Build.VERSION_CODES.O)
class PurchaseViewModel(application: Application,
                        val id:Long,
                        val stockRepo: StockRepositories,
                        val expenseRepo: ExpensesRepository,
                        val logRepo: LogsRepository
): AndroidViewModel(application) {

    //expenses
    var ecId = MutableLiveData<Long?>(null)
    val allExpenseCategory=expenseRepo.getExpenseCateroryModel()//expenseCategoryDao.getAllExpenseCategoryModel()
    val _allExpenseCategorName = MutableLiveData<List<String>>()
    val allExpenseCategoryName:LiveData<List<String>> get() =_allExpenseCategorName
    val _allExpenseFromDb = MutableLiveData<List<DiscountAdapterModel>>()
    val allExpensesFromDB :LiveData<List<DiscountAdapterModel>> get() = _allExpenseFromDb
    val _unfilteredExpesne=MutableLiveData<List<DiscountAdapterModel>>()

    val expenseIsKeeped=expenseRepo.getExpenseIsKeeped(id)

    private val _selectedECSpinner = MutableLiveData<String>()
    val selectedECSpinner: LiveData<String> get() = _selectedECSpinner
    private val _selectedYearSpinner=MutableLiveData<String>()
    val selectedYearSpinner:LiveData<String>get()=_selectedYearSpinner
    private val _selectedMonthSpinner=MutableLiveData<String>()
    val selectedMonthSpinner:LiveData<String>get()=_selectedMonthSpinner
    private val _isNavigateToPurchase=MutableLiveData<Long?>(null)
    val isNavigateToPurchase:LiveData<Long?> get()=_isNavigateToPurchase
    val expenseSum =MutableLiveData<String>("Rp.")
    //purchase
    val suplierDummy= expenseRepo.getAllSuplier()//suplierDao.getAllSuplier()

    private val searchQuery = MutableLiveData<String>()
    val allSubProductFromDb:
            LiveData<List<SubWithPriceModel>?> = searchQuery.switchMap{ query ->
                stockRepo.getSubProductWithPrice(query)
    }

    val inventoryPurchaseList=expenseRepo.getInventoryPurchaseList(id)


    val pDiscountList=expenseRepo.getPDiscountByExpense(id)

    val totalTransSum: LiveData<String> = MediatorLiveData<String>().apply {
        var purchaseSum = 0.0
        var discountSum = 0.0

        fun update() {
            value = formatRupiah(purchaseSum + discountSum)
        }

        addSource(inventoryPurchaseList) { list ->
            purchaseSum = list.sumOf { it.totalPrice }
            update()
        }
        addSource(pDiscountList) { list ->
            discountSum = list.sumOf { it.payment_ammount?.toDouble() ?: 0.0}
            update()
        }
    }
    private var offset = 0
    private val limit = 50
    private var hasMoreData = true
    private var monthString: String?=null
    private var yearString: String?=null

    private var _selectedItemPosition: Int = 0
    val selectedItemPosition: Int get() = _selectedItemPosition

    val queryM=MutableLiveData<String?>()


    private val _isAddItemClick=MutableLiveData<Boolean>(false)
    val isAddItemClick:LiveData<Boolean> get() = _isAddItemClick

    private val _isCrudSucsess=MutableLiveData<String?>(null)
    val isCrudSucsess:LiveData<String?> get() = _isCrudSucsess

    private val _isAddInventorySucsess=MutableLiveData<String?>(null)
    val isAddInventorySucsess:LiveData<String?> get() = _isAddInventorySucsess

    private val _isNavigateToExpense=MutableLiveData<Boolean>(false)
    val isNavigateToExpense:LiveData<Boolean> get() = _isNavigateToExpense

    val inventoryPurchase=MutableLiveData<InventoryPurchase?>()
    val expenseMutable=MutableLiveData<Expenses>()

    val subProductName=MutableLiveData<String>("")
    val suplierName=MutableLiveData<String>("")
    val productPrice=MutableLiveData<Double>(0.0)
    val productNet=MutableLiveData<Double>(0.0)
    val productQty=MutableLiveData<Int>(1)

    private val _transSumDateLongClick = MutableLiveData<Boolean>()
    val transSumDateLongClick:LiveData<Boolean> get() = _transSumDateLongClick

    private val _showSaveToInventoryConfirmDialog = MutableLiveData<Boolean>()
    val showSaveToInventoryConfirmDialog:LiveData<Boolean> get() = _showSaveToInventoryConfirmDialog

    private val _isDiscountClicked=MutableLiveData<InventoryPurchase?>()
    val isDiscountClicked:LiveData<InventoryPurchase?> get() = _isDiscountClicked



    val totalPrice = MediatorLiveData<Double>().apply {
        addSource(productPrice) { calculateTotalPrice() }
        addSource(productNet) { calculateTotalPrice() }
        addSource(productQty) { calculateTotalPrice() }
    }

    private fun calculateTotalPrice() {
        val price = productPrice.value ?: 0.0
        val net = productNet.value ?: 0.0
        val qty = productQty.value ?: 0
        totalPrice.value = price * net * qty
    }

    fun resetLogs() {
        offset = 0
        _allExpenseFromDb.value = emptyList()
        _unfilteredExpesne.value= emptyList()
        hasMoreData=true
    }

    fun updateExpenseName(){
        viewModelScope.launch {
            val supName:String=suplierName.value?:""
            expenseRepo.updateExpenseName(id,"Bayar nota $supName")
        }
    }

    fun getExpense(id:Long){
        viewModelScope.launch {
            if (id!=-1L){
                val expense=expenseRepo.getExpensesById(id)//getExpensesById(id)
                expenseMutable.value=expense
                suplierName.value = expense.expense_name.replace("Bayar nota ","")
            }
        }
    }

    fun searchProduct(query: String) {
        if (inventoryPurchase.value==null){
            searchQuery.value = query
            val selectedSubProduct = allSubProductFromDb.value?.find { it.subProduct.sub_name == query }
            productPrice.value = selectedSubProduct?.purchasePrice?.toDouble() ?: 0.0
            if((selectedSubProduct?.purchasePrice ?: 0) > 231000){
                productNet.value = 1.0
            }else{
                productNet.value = selectedSubProduct?.default_net?:0.0
            }
        }
    }

    fun onBtnSimppanClick(){
        _isNavigateToExpense.value=true
    }

    fun insertPurchase(){
        viewModelScope.launch{
            val item=InventoryPurchase()
            item.subProductName=subProductName.value?:""
            item.net=productNet.value?.toDouble() ?: 0.0
            item.batchCount=productQty.value?.toDouble() ?: 0.0
            item.price=productPrice.value?.toInt() ?: 0
            item.totalPrice=totalPrice.value?.toDouble() ?: 0.0
            item.id= System.currentTimeMillis()
            item.status="PENDING"
            item.expensesId=id
            item.needsSyncs=1
            item.id=inventoryPurchase.value?.id ?: 0L
            expenseRepo.insertPurchase(item,subProductName.value).onSuccess {
                clearAllButName()
                _isAddItemClick.value=true
                if (inventoryPurchase.value!=null) clearAllMutables()
                _isCrudSucsess.value = Constants.CRUDSTATUS.SUCSESS

            }.onFailure {
                    throwable ->
                Log.e("PurchaseProbs", "failed: ${throwable.message}", throwable)
                _isCrudSucsess.value = Constants.CRUDSTATUS.FAILED

                //show snackbar that said insert failed
            }
        }
    }

    fun rvClick(item: InventoryPurchase){
        subProductName.value=item.subProductName
        productPrice.value=item.price.toDouble()
        productQty.value=item.batchCount.toInt()
        productNet.value=item.net
        totalPrice.value=item.totalPrice
        inventoryPurchase.value=item
    }
    fun clearAllMutables(){
        subProductName.value=""
        productPrice.value=0.0
        productQty.value=1
        productNet.value=0.0
        totalPrice.value=0.0
        inventoryPurchase.value=null
    }
    fun addInventoryLog(){
        viewModelScope.launch {
            stockRepo.insertDetailWarnaFromPurchase(inventoryPurchaseList.value,Date(),id).onSuccess {
                _isAddInventorySucsess.value= Constants.CRUDSTATUS.SUCSESS
            }.onFailure {throwable ->
                _isAddInventorySucsess.value= Constants.CRUDSTATUS.FAILED
                Log.e(tagp,"$throwable")
            }
        }
    }


    fun deletePurchase(purchase: InventoryPurchase){
        viewModelScope.launch {
            Log.i(tagp,"view model deletePurchaseCalled")
            expenseRepo.deletePurchase(purchase).onSuccess {

            }.onFailure { throwable ->
            }
        }
        _isAddItemClick.value=true
    }

    fun onClearClick(){
        subProductName.value=""
        clearAllMutables()
        //clearAllButName()
    }
    fun clearAllButName(){
        productQty.value=1
    }
    fun updateLongClickedDate(date:Date){
        viewModelScope.launch {
            if (id!=-1L) {
                val expense=expenseRepo.getExpensesById(id)
                expense.expense_date = date
                expenseRepo.updateExpense(expense)
                expenseMutable.value=expense
            }
        }
    }
    fun addDiscount(price:Int){
        viewModelScope.launch {
            val purchaseDiscount= PurchaseDiscount()
            purchaseDiscount.id= System.currentTimeMillis()
            purchaseDiscount.discountName="Diskon"
            purchaseDiscount.discountValue=price*-1
            purchaseDiscount.expenseId=id
            expenseRepo.insertPurchaseDiscount(purchaseDiscount).onSuccess {

            }   .onFailure {

            }
        }
    }

    fun deleteDiscount(paymentModel: PaymentModel){
        viewModelScope.launch {
            expenseRepo.deletePurchaseDiscount(paymentModel)
        }
    }
    fun onShowConfirmationDialog(){
        _showSaveToInventoryConfirmDialog.value=true
    }
    fun onShowedConfirmationDialog(){
        _showSaveToInventoryConfirmDialog.value=false
    }
    fun onInventorySuccessed(){
        _isAddInventorySucsess.value=null
    }


//expenses

    fun getExpenseSumFromDB(){
        viewModelScope.launch {
           val sum= expenseRepo.getExpenseSum(queryM.value,monthString,yearString,ecId.value)
            expenseSum.value = formatRupiah(sum?.toDouble())?: "Rp."
        }
    }
    fun deleteExpense(model: DiscountAdapterModel){
        viewModelScope.launch {
            val id=model.id
            expenseRepo.deleteExpensesToDao(id!!.toInt())
            updateRv4()
        }
    }
    fun setSelectedECValue(value: String) {
        viewModelScope.launch {
            resetLogs()
            val id = expenseRepo.getCategoryIdByName(value)//getCEIdByName(value)
            ecId.value = id
            _selectedECSpinner.value = value
            updateRv4()
        }
    }
    fun setSelectedYearValue(value: String){
        viewModelScope.launch {
            resetLogs()
            _selectedYearSpinner.value=value
            yearString=if(_selectedYearSpinner.value=="ALL") null else _selectedYearSpinner.value
            updateRv4()
        }
    }

    fun setSelectedMonthValue(value: String){
        viewModelScope.launch {
            resetLogs()
            _selectedMonthSpinner.value=value
            monthString = getMonthNumber(_selectedMonthSpinner.value)

            updateRv4()
        }
    }
    fun filterProduct(query: String?) {
        viewModelScope.launch {
            resetLogs()
            if(!query.isNullOrEmpty()) {
                queryM.value=query
            } else {
                queryM.value=null
                //list.addAll(_unfilteredExpesne.value!!)
            //    _allExpenseFromDb.value =list
            }
            val lislistByName=performDataFiltering(monthString,yearString)//expenseRepo.getExpenseByQuery(query,monthString,yearString,null,limit,offset)
            getExpenseSumFromDB()
            _allExpenseFromDb.value =lislistByName//distinctList
            //list.addAll(lislistByName)
            //val distinctList = lislistByName.distinctBy { it.id}
        }
    }
    fun saveSelectedItemPosition(itemId: Long) {
        _selectedItemPosition = _allExpenseFromDb.value?.sortedByDescending { it.date }?.indexOfFirst { it.id == itemId } ?: 0
        Log.i("SelectedRvPos"," itemId=$itemId, selected position: ${_selectedItemPosition}, clicked date ")
    }
    fun insertExpenseCategory(categoryName:String){
        viewModelScope.launch {
            val expenseCategory= ExpenseCategory()
            expenseCategory.expense_category_name=categoryName
            expenseCategory.eCCloudId=System.currentTimeMillis()
            expenseRepo.insertExpensesCategory(expenseCategory)
            getAllexpenseCategory()
        }
    }
    fun updateExpenseCategory(category: CategoryModel){
        viewModelScope.launch {
            val expenseCategory= ExpenseCategory()
            expenseCategory.id =category.id
            expenseCategory.expense_category_name=category.categoryName
            expenseCategory.needsSyncs=1
            expenseRepo.updateExpensesCategory(expenseCategory)
        }
    }
    fun deleteExpenseCategory(categoryModel: CategoryModel){
        viewModelScope.launch{
            expenseRepo.deleteExpensesCategoryToDao(categoryModel.id)
            getAllexpenseCategory()
        }
    }
    fun getAllexpenseCategory(){
        viewModelScope.launch {
            val list =expenseRepo.getAllExpenseCategoryName()
            val l =list.toMutableList()
            l.add(0,"ALL")
            _allExpenseCategorName.value=l
        }
    }
    fun insertExpense(expenseNamed:String, expenseAmmount:Int?, expenseDate: Date, expenseCatName:String){
        viewModelScope.launch{
            val expenses= Expenses()
            val catId =expenseRepo.getCategoryIdByName(expenseCatName)///getECIdByName(expenseCatName)
            expenses.expense_name=expenseNamed
            expenses.expense_ammount=expenseAmmount
            expenses.expense_date=expenseDate
            expenses.expense_ref=UUID.randomUUID().toString()
            expenses.expense_category_id=catId?:0
            expenses.expenseCloudId=System.currentTimeMillis()
            expenses.needsSyncs=1
            expenses.id= System.currentTimeMillis()
            expenseRepo.insertExpense(expenses)

            updateRv4()
        }
    }
    @RequiresApi(Build.VERSION_CODES.O)
    fun updateExpenses(expensesM: DiscountAdapterModel){
        viewModelScope.launch {
            val expenses= Expenses()
            val catId =expenseRepo.getCategoryIdByName(expensesM.expense_category_name?:"")//getECIdByName(expensesM.expense_category_name!!)
            expenses.id=expensesM.id!!
            expenses.expense_name=expensesM.expense_name!!
            expenses.expense_category_id= catId?:0
            expenses.expense_ammount=expensesM.expense_ammount
            expenses.expense_ref=expensesM.expense_ref!!
            expenses.expense_date=expensesM.date
            expenses.needsSyncs=1
            expenseRepo.updateExpense(expenses)
            updateRv4()
        }
    }
    fun loadMoreData() {
        if (!hasMoreData) return
        updateRv4()
    }

    @RequiresApi(Build.VERSION_CODES.O)
    fun updateRv4(){
        viewModelScope.launch {

           val list = performDataFiltering(monthString, yearString)
            getExpenseSumFromDB()

            _allExpenseFromDb.value = list
            _unfilteredExpesne.value=list
        }
    }
    private suspend fun performDataFiltering(startDate: String?, endDate: String?): List<DiscountAdapterModel> {
       return withContext(Dispatchers.IO){
            //expenseRepo.getExpenseByQuery(queryM.value,monthString,yearString,ecId.value,limit,offset)
            val a = expenseRepo.getExpenseByQuery(queryM.value,monthString,yearString,ecId.value,limit,offset)//expenseRepo.getFilteredExpense(startDate,endDate,ecId.value,limit,offset)
            if (a.isNotEmpty()) {
                offset += limit
            }
            if (a.size < limit) {
                hasMoreData = false
            }
            val currentLogs = _unfilteredExpesne.value.orEmpty()
            val uniqueNewLogs = a.filterNot { newLog -> currentLogs.any { it.expense_ref == newLog.expense_ref } }

           currentLogs + uniqueNewLogs
        }
    }

    fun onTxtTransSumLongClikc(){
        _transSumDateLongClick.value = true
    }
    fun onTxtTransSumLongClikced(){_transSumDateLongClick.value = false}
    fun onItemAdded(){
        _isAddItemClick.value=false
    }

    fun onNavigatedToExpense(){
        _isNavigateToExpense.value=false
    }
    fun onDiscountClick(){
        val purchase=InventoryPurchase()
        _isDiscountClicked.value=purchase
    }
    fun onDiscountClicked(){
        _isDiscountClicked.value=null
    }

    fun addNewExpense(){
         viewModelScope.launch {
             val expenses=Expenses()
             expenses.expense_ammount=0
             expenses.expense_ref=UUID.randomUUID().toString()
             expenses.expense_category_id=expenseRepo.getCategoryIdByName("BELI BARANG")?:0
             expenses.expense_name="Bayar ${suplierName.value}"
             expenses.expense_date=Date()
             expenses.expenseCloudId=System.currentTimeMillis()
             expenses.needsSyncs=1
             val eId = expenseRepo.insertExpense(expenses)
             onNavigateToPurcase(eId)
         }
    }

    fun onNavigateToPurcase(id:Long){
        _isNavigateToPurchase.value=id
    }

    fun onNavigatedToPurchase(){
        _isNavigateToPurchase.value=null
    }



}