package io.github.trunone.folder_sync

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView

class SyncPairAdapter(
    private var pairs: List<SyncPair>,
    private val onItemClick: (SyncPair) -> Unit,
    private val onDeleteClick: (SyncPair) -> Unit
) : RecyclerView.Adapter<SyncPairAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvName: TextView = view.findViewById(R.id.tv_name)
        val tvSource: TextView = view.findViewById(R.id.tv_source)
        val tvDest: TextView = view.findViewById(R.id.tv_dest)
        val btnDelete: ImageButton = view.findViewById(R.id.btn_delete)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_sync_pair, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val pair = pairs[position]
        val context = holder.itemView.context
        holder.tvName.text = pair.name
        holder.tvSource.text = context.getString(R.string.source_label, displayPath(context, pair.sourceUri))
        holder.tvDest.text = context.getString(R.string.dest_label, displayPath(context, pair.destUri))

        holder.itemView.setOnClickListener { onItemClick(pair) }
        holder.btnDelete.setOnClickListener { onDeleteClick(pair) }
    }

    private fun displayPath(context: Context, uriString: String): String {
        val uri = uriString.toUri()
        return PathUtils.getPath(context, uri)
            ?: runCatching { DocumentFile.fromTreeUri(context, uri)?.name }.getOrNull()
            ?: uriString
    }

    override fun getItemCount() = pairs.size

    fun updateList(newPairs: List<SyncPair>) {
        val oldPairs = pairs
        val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
            override fun getOldListSize() = oldPairs.size
            override fun getNewListSize() = newPairs.size
            override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
                return oldPairs[oldItemPosition].id == newPairs[newItemPosition].id
            }

            override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
                return oldPairs[oldItemPosition] == newPairs[newItemPosition]
            }
        })
        pairs = newPairs
        diff.dispatchUpdatesTo(this)
    }
}
