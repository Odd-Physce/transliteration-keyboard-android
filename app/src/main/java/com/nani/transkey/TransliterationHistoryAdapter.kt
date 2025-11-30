package com.nani.transkey

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.RecyclerView

class TransliterationHistoryAdapter(
    private val items: List<TransliterationHistoryItem>
) : RecyclerView.Adapter<TransliterationHistoryAdapter.HistoryViewHolder>() {

    class HistoryViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val textInput: TextView = view.findViewById(R.id.textHistoryInput)
        val textOutput: TextView = view.findViewById(R.id.textHistoryOutput)
        val textMeta: TextView = view.findViewById(R.id.textHistoryMeta)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HistoryViewHolder {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_transliteration_history, parent, false)
        return HistoryViewHolder(v)
    }

    override fun onBindViewHolder(holder: HistoryViewHolder, position: Int) {
        val item = items[position]
        holder.textInput.text = item.input
        holder.textOutput.text = item.output
        holder.textMeta.text = "${item.lang} · ${item.mode}"

        val ctx = holder.itemView.context

        // Tap → copy native output
        holder.itemView.setOnClickListener {
            copyToClipboard(ctx, item.output)
            Toast.makeText(ctx, "Copied output to clipboard", Toast.LENGTH_SHORT).show()
        }

        // Long press → share
        holder.itemView.setOnLongClickListener {
            shareText(ctx, item.output)
            true
        }
    }

    override fun getItemCount(): Int = items.size

    private fun copyToClipboard(context: Context, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("TransKey output", text))
    }

    private fun shareText(context: Context, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(
            Intent.createChooser(intent, "Share transliteration via")
        )
    }
}
