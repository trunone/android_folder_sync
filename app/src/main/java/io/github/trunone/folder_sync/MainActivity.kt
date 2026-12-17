package io.github.trunone.folder_sync

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton

class MainActivity : AppCompatActivity() {

    private lateinit var rvSyncPairs: RecyclerView
    private lateinit var fabAdd: FloatingActionButton
    private lateinit var adapter: SyncPairAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        if (savedInstanceState == null) {
            checkPermissions()
        }

        rvSyncPairs = findViewById(R.id.rv_sync_pairs)
        fabAdd = findViewById(R.id.fab_add)

        adapter = SyncPairAdapter(emptyList(), { pair ->
            // On Item Click
            val intent = Intent(this, SyncActivity::class.java)
            intent.putExtra("SYNC_PAIR_ID", pair.id)
            startActivity(intent)
        }, { pair ->
            // On Delete Click
            SyncPairRepository.deleteSyncPair(this, pair.id)
            refreshList()
        })

        rvSyncPairs.layoutManager = LinearLayoutManager(this)
        rvSyncPairs.adapter = adapter

        fabAdd.setOnClickListener {
            val intent = Intent(this, SyncActivity::class.java)
            startActivity(intent)
        }
    }

    override fun onResume() {
        super.onResume()
        refreshList()
    }

    private fun refreshList() {
        val list = SyncPairRepository.getAllSyncPairs(this)
        adapter.updateList(list)
    }

    private fun checkPermissions() {
        if (StoragePermissions.hasStorageAccess(this)) {
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                startActivity(StoragePermissions.allFilesAccessIntent(this))
            } catch (e: Exception) {
                // Some devices do not expose this settings screen; sync will
                // still ask for the permission when started.
            }
        } else {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                ),
                100
            )
        }
    }
}
