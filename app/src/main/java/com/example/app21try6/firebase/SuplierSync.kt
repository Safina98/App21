//package com.example.app21try6.firebase
//
//
//import android.app.Application
//import com.example.app21try6.database.VendibleDatabase
//import com.example.app21try6.database.daos.SuplierDao
//import com.google.firebase.database.FirebaseDatabase
//import kotlinx.coroutines.CoroutineScope
//import kotlinx.coroutines.Dispatchers
//import kotlinx.coroutines.SupervisorJob
//import kotlinx.coroutines.flow.collect
//import kotlinx.coroutines.launch
//import kotlinx.coroutines.sync.Mutex
//import kotlinx.coroutines.sync.withLock
//import kotlinx.coroutines.tasks.await
//import kotlinx.coroutines.withTimeoutOrNull
//import com.example.app21try6.database.tables.SuplierTable
//import com.google.firebase.database.ChildEventListener
//import com.google.firebase.database.DataSnapshot
//import com.google.firebase.database.DatabaseError
//
//import com.google.firebase.database.MutableData
//import com.google.firebase.database.Transaction
//import kotlinx.coroutines.suspendCancellableCoroutine
//import kotlin.coroutines.resume
//
//object SuplierSync {
//
//    private enum class UploadResult{UPLOADED, CLOUD_NEWER, FAILED}
//    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
//    private val mutex = Mutex()
//    private val downloadMutex = Mutex()
//    private lateinit var dao: SuplierDao
//    private val root by lazy { FirebaseConnection.db.getReference("supliers") }
//
//    /** Call once from Application.onCreate, after FirebaseConnection.start(). */
//    fun init(application: Application) {
//        dao = VendibleDatabase.getInstance(application).suplierDao
//
//        // Trigger 2: every time the device (re)connects, upload whatever is still pending.
//        // This also runs at app start, as soon as the connection is up.
//        scope.launch {
//            FirebaseConnection.isConnected.collect { connected ->
//                if (connected) upload()
//            }
//        }
//        startListening()
//    }
//    /** Trigger 1: call after every local insert, update or delete. */
//    fun requestUpload() {
//        scope.launch { upload() }
//    }
//
//    private suspend fun upload() = mutex.withLock {
//        if (!FirebaseConnection.isConnected.value) {
//            SyncLog.d("Supplier upload skipped: offline (will run when back online)")
//            return@withLock
//        }
//
//        val pending = dao.getAllNeedsSync()
//        SyncLog.d("Supplier upload: ${pending.size} row(s) pending")
//
//        for (s in pending) {
//            var result = try{
//                withTimeoutOrNull(15_000) { uploadIfNewer(s) }
//            }
//            catch (e: kotlinx.coroutines.CancellationException){
//                throw e
//            }catch (e: Exception){
//                SyncLog.e("Suplier ${e}")
//
//            }
//            when (result){
//                UploadResult.UPLOADED->{
//                    dao.markAsSynced(s.id,s.updatedAt)
//                    SyncLog.d("Suplier ${s.suplierName} uploaded")
//                }
//                UploadResult.CLOUD_NEWER->{
//                    // Nothing to upload. The listener brings the newer cloud version into Room.
//                    dao.markAsSynced(s.id,s.updatedAt)
//                    SyncLog.d("Supplier ${s.suplierName} skipped: cloud is same or newer")
//                }
//                UploadResult.FAILED,null->{
//                    SyncLog.e("Supplier ${s.suplierName} NOT uploaded, stays pending")
//                    break
//                }
//            }
//        }
//    }
//
//    private suspend fun uploadIfNewer(s: SuplierTable): UploadResult =
//        suspendCancellableCoroutine { cont ->
//            root.child(s.id.toString()).runTransaction(object : Transaction.Handler{
//                override fun doTransaction(current: MutableData): Transaction.Result{
//                    val cloudUpdatedAt=current.child("updatedAt").getValue(Long::class.java)
//                    if (cloudUpdatedAt!=null && cloudUpdatedAt >= s.updatedAt){
//                        return Transaction.abort()
//                    }
//                    current.value=mapOf(
//                        "id" to s.id,
//                        "suplierName" to s.suplierName,
//                        "suplierLocation" to s.suplierLocation,
//                        "isDeleted" to s.isDeleted,
//                        "updatedAt" to s.updatedAt
//                    )
//                    return Transaction.success(current)
//                }
//
//                override fun onComplete(
//                    error: DatabaseError?,
//                    commited: Boolean,
//                    snapshot: DataSnapshot?
//                ) {
//                    when{
//                        error!=null->{
//                            SyncLog.e("Transaction error for ${s.suplierName}: ${error.code} ${error.message}")
//                            cont.resume(UploadResult.FAILED)
//                        }
//                        commited->{cont.resume(UploadResult.UPLOADED)}
//                        else->cont.resume(UploadResult.CLOUD_NEWER)
//                    }
//                }
//
//
//
//            })
//
//        }
//    private fun startListening(){
//        root.addChildEventListener(object : ChildEventListener{
//            override fun onChildAdded(snapshot: DataSnapshot, previousChildName:String?)=merge(snapshot)
//            override fun onChildChanged(snapshot: DataSnapshot,previousChildName:String?)=merge(snapshot)
//            override fun onChildRemoved(snapshot: DataSnapshot) =delete(snapshot)
//            override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?){}
//            override fun onCancelled(error: DatabaseError) {
//                SyncLog.d("Suppier listener cancelled: ${error.code} ${error.message}")
//            }
//        })
//    }
//    fun delete(snapshot: DataSnapshot){
//        val id=snapshot.child("id").getValue(Long::class.java) ?: snapshot.key?.toLongOrNull() ?: return
//        scope.launch {
//            downloadMutex.withLock {
//                dao.delete(id)
//            }
//        }
//
//    }
//    private fun merge(snapshot: DataSnapshot){
//        val id=snapshot.child("id").getValue(Long::class.java) ?: snapshot.key?.toLongOrNull() ?: return
//        val name = snapshot.child("suplierName").getValue(String::class.java) ?: ""
//        val location = snapshot.child("suplierLocation").getValue(String::class.java) ?: ""
//        val isDeleted = snapshot.child("isDeleted").getValue(Boolean::class.java) ?: false
//        val updatedAt = snapshot.child("updatedAt").getValue(Long::class.java) ?: 0L
//
//        scope.launch {
//            downloadMutex.withLock {
//                val local = dao.getById(id)
//                // Cloud wins only if it is strictly newer. Equal means it is our own upload coming back.
//                if (local != null && local.updatedAt >= updatedAt) return@withLock
//
//                dao.upsertFromCloud(
//                    SuplierTable(
//                        id=id,
//                        suplierName = name,
//                        suplierLocation = location,
//                        isDeleted=isDeleted,
//                        updatedAt=updatedAt
//                    )
//                )
//
//                SyncLog.d("Suplier $name downloaded (updatedAd=$updatedAt)")
//
//            }
//        }
//
//    }
//
//}