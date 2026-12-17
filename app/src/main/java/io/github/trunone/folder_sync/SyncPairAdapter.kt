package io.github.trunone.folder_sync

import android.content.Context
import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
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
        val tvArgs: TextView = view.findViewById(R.id.tv_args)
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
        holder.tvName.text = pair.name.replace(" -> ", " \u2192 ")
        holder.tvSource.text = displayPath(context, pair.sourceUri)
        holder.tvDest.text = displayPath(context, pair.destUri)

        val args = pair.rsyncArgs.ifBlank { context.getString(R.string.default_rsync_args) }
        val deletesExtraFiles = runCatching {
            SyncLogic.isDeleteRequested(SyncLogic.tokenizeArgs(args))
        }.getOrDefault(false)
        holder.tvArgs.text = context.getString(
            if (deletesExtraFiles) R.string.options_summary_delete else R.string.options_summary,
            args
        )
        val backgroundColor = ContextCompat.getColor(
            context,
            if (deletesExtraFiles) R.color.pill_warning_bg else R.color.pill_bg
        )
        val textColor = ContextCompat.getColor(
            context,
            if (deletesExtraFiles) R.color.pill_warning_text else R.color.on_surface_variant
        )
        ViewCompat.setBackgroundTintList(holder.tvArgs, ColorStateList.valueOf(backgroundColor))
        holder.tvArgs.setTextColor(textColor)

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
