package io.github.trunone.folder_sync

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton

class MainActivity : AppCompatActivity() {

    private lateinit var rvSyncPairs: RecyclerView
    private lateinit var fabAdd: ExtendedFloatingActionButton
    private lateinit var emptyState: View
    private lateinit var adapter: SyncPairAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        if (savedInstanceState == null) {
            checkPermissions()
        }

        rvSyncPairs = findViewById(R.id.rv_sync_pairs)
        fabAdd = findViewById(R.id.fab_add)
        emptyState = findViewById(R.id.empty_state)

        adapter = SyncPairAdapter(emptyList(), { pair ->
            // On Item Click
            val intent = Intent(this, SyncActivity::class.java)
            intent.putExtra("SYNC_PAIR_ID", pair.id)
            startActivity(intent)
        }, { pair ->
            // On Delete Click
            confirmDelete(pair)
        })

        rvSyncPairs.layoutManager = LinearLayoutManager(this)
        rvSyncPairs.adapter = adapter

        val addClickListener = View.OnClickListener {
            startActivity(Intent(this, SyncActivity::class.java))
        }
        fabAdd.setOnClickListener(addClickListener)
        findViewById<Button>(R.id.btn_empty_add).setOnClickListener(addClickListener)
    }

    override fun onResume() {
        super.onResume()
        refreshList()
    }

    private fun confirmDelete(pair: SyncPair) {
        val displayName = pair.name.replace(" -> ", " \u2192 ")
        AlertDialog.Builder(this)
            .setTitle(R.string.delete_pair_title)
            .setMessage(getString(R.string.delete_pair_message, displayName))
            .setPositiveButton(R.string.remove) { _, _ ->
                SyncPairRepository.deleteSyncPair(this, pair.id)
                refreshList()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun refreshList() {
        val list = SyncPairRepository.getAllSyncPairs(this)
        adapter.updateList(list)
        val isEmpty = list.isEmpty()
        emptyState.visibility = if (isEmpty) View.VISIBLE else View.GONE
        rvSyncPairs.visibility = if (isEmpty) View.GONE else View.VISIBLE
        fabAdd.visibility = if (isEmpty) View.GONE else View.VISIBLE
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
