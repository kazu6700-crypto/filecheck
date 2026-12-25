package com.brinworks.filecheck.ui

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.brinworks.filecheck.R
import com.brinworks.filecheck.engine.FileResult
import com.brinworks.filecheck.engine.FileState
import com.brinworks.filecheck.engine.formatByteSize

class FileAdapter(private val onClick: (FileResult) -> Unit) :
    RecyclerView.Adapter<FileAdapter.VH>() {

    private var items: List<FileResult> = emptyList()

    fun submit(list: List<FileResult>) {
        items = list
        notifyDataSetChanged()
    }

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val dot: View = v.findViewById(R.id.dot)
        val tvName: TextView = v.findViewById(R.id.tvName)
        val tvPath: TextView = v.findViewById(R.id.tvPath)
        val tvTags: TextView = v.findViewById(R.id.tvTags)
        val tvSize: TextView = v.findViewById(R.id.tvSize)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_file, parent, false)
        return VH(v)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val f = items[position]
        val ctx = holder.itemView.context
        holder.tvName.text = f.fileName
        holder.tvPath.text = f.displayPath
        holder.tvTags.text = Labels.tagSummary(f)
        holder.tvSize.text = f.sizeBytes?.let { formatByteSize(it) } ?: ""

        val colors = ThemeColorsProvider.of(ctx)
        val color = when {
            f.signatureMatch || f.isApkUnsigned -> colors.navy
            f.hasMismatch -> colors.caution
            f.state != FileState.CHECKED -> colors.dotIdle
            else -> colors.dotIdle
        }
        val tint = ColorStateList.valueOf(color)
        holder.dot.backgroundTintList = tint
        holder.itemView.setOnClickListener { onClick(f) }
    }
}
