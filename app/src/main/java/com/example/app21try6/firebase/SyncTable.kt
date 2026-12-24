package com.example.app21try6.firebase
import com.google.firebase.database.ChildEventListener
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.MutableData
import com.google.firebase.database.Transaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

class SyncTable <T>(
  val node:String,
    private val scope: CoroutineScope,
    private val getPending:suspend () -> List<T>,
    private val idOf: (T) -> Long,
    private val updatedAtOf: (T) -> Long,
    private val toMap: (T) -> Map<String, Any?>,
    private val markSynced : suspend (id:Long, updatedAt:Long)->Unit,
    private val getLocalUpdatedAt:suspend (id:Long) ->Long?,
    private val fromSnapshot: (DataSnapshot)-> T?,
    private val saveFromCloud : suspend (T) -> Unit
){
    private enum class UploadResult {UPLOADED, CLOUD_NEWER, FAILED}
    private val root by lazy { FirebaseConnection.db.getReference(node) }
    private val uploadMutex = Mutex()
    private val downloadMutex= Mutex()


    suspend fun upload() = uploadMutex.withLock {
        if(!FirebaseConnection.isConnected.value){
            SyncLog.d("[$node] upload skipped: offline")
            return@withLock
        }
        val pending = getPending()
        if(pending.isEmpty()) return@withLock

        SyncLog.d("[$node] upload: ${pending.size} rows pending")

        for (item in pending){
            val id = idOf(item)
            val updatedAt = updatedAtOf(item)

            val result = try{
                withTimeoutOrNull(15_000){updateIfNewer(id,updatedAt,toMap(item))}
            }catch (e: CancellationException){
                throw e
            }catch (e: Exception){
                SyncLog.e("[$node] $id upload error",e)
                null
            }

            when (result){
                UploadResult.UPLOADED -> {
                    markSynced(id,updatedAt)
                    SyncLog.d("[$node] $id skipped: cloud is same or newer")
                }

                UploadResult.CLOUD_NEWER ->{
                    markSynced(id,updatedAt)
                    SyncLog.d("[$node] $id skipped: cloud is same or newer")
                }

                UploadResult.FAILED,null->{
                    SyncLog.e("[$node] $id NOT uploaded, stays pending")
                    break
                }
            }
        }
    }

    private suspend fun updateIfNewer(id:Long, updatedAt:Long,data:Map<String,Any?>): UploadResult=
        suspendCancellableCoroutine { cont->
            root.child(id.toString()).runTransaction(object : Transaction.Handler{
                override fun doTransaction(current: MutableData): Transaction.Result {
                    val cloudUpdateAt = current.child("UpdatedAt").getValue(Long::class.java)
                    if (cloudUpdateAt !=null && cloudUpdateAt >= updatedAt) return Transaction.abort()
                    current.value=data
                    return Transaction.success(current)
                }

                override fun onComplete(
                    error: DatabaseError?,
                    commited: Boolean,
                    snapshot: DataSnapshot?
                ) {
                    when{
                        error !=null -> {
                            SyncLog.e("[$node] transaction error for $id : ${error.code} ${error.message}")
                            cont.resume(UploadResult.FAILED)
                        }
                        commited -> cont.resume(UploadResult.UPLOADED)
                        else -> cont.resume(UploadResult.CLOUD_NEWER)
                    }
                }
            })

    }
    fun startListening(){
        root.addChildEventListener( object : ChildEventListener {
            override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) = merge(snapshot)
            override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) = merge(snapshot)
            override fun onChildRemoved(snapshot: DataSnapshot) {}
            override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) {}
            override fun onCancelled(error: DatabaseError) {
                SyncLog.e(" [$node] listener cancelled: ${error.code} ${error.message}")
            }
        })

    }
    private fun merge(snapshot: DataSnapshot){
        val item = fromSnapshot(snapshot) ?: return //read on the callback thread
        scope.launch {
            downloadMutex.withLock {
                val id = idOf(item)
                val localUpdatedAt = getLocalUpdatedAt(id)
                //cloud wins only if strictly newwe. Equal means our own upload coming back.
                if (localUpdatedAt !=null && localUpdatedAt >= updatedAtOf(item)) return@withLock
                try {
                    saveFromCloud(item)
                    SyncLog.d("[$node] $id downloaded (updated At = ${updatedAtOf(item)})")
                }catch (e: CancellationException){
                    throw e
                }catch (e: Exception){
                    SyncLog.e("[$node] could not be saved locally")
                }
            }
        }

    }
    suspend fun hasPending() : Boolean = getPending().isNotEmpty()
}