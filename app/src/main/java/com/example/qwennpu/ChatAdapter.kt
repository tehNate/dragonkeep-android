package com.example.qwennpu

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView

class ChatAdapter(
    private val messages: MutableList<ChatMessage>
) : RecyclerView.Adapter<ChatAdapter.ViewHolder>() {

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val messageText: TextView = view.findViewById(R.id.messageText)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_message, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val msg = messages[position]
        holder.messageText.text = msg.text

        val isUser = msg.isUser
        val context = holder.itemView.context

        val params = holder.messageText.layoutParams as ViewGroup.MarginLayoutParams
        if (isUser) {
            params.marginEnd = 0
            params.marginStart = 96
            holder.messageText.textAlignment = View.TEXT_ALIGNMENT_TEXT_END
            holder.messageText.setBackgroundColor(
                ContextCompat.getColor(context, android.R.color.holo_purple)
            )
        } else {
            params.marginStart = 0
            params.marginEnd = 96
            holder.messageText.textAlignment = View.TEXT_ALIGNMENT_TEXT_START
            holder.messageText.setBackgroundColor(
                ContextCompat.getColor(context, android.R.color.darker_gray)
            )
        }
        holder.messageText.layoutParams = params
        holder.messageText.setTextColor(
            ContextCompat.getColor(context, android.R.color.black)
        )
    }

    override fun getItemCount(): Int = messages.size

    fun addMessage(msg: ChatMessage) {
        messages.add(msg)
        notifyItemInserted(messages.size - 1)
    }

    fun updateLastMessage(text: String) {
        if (messages.isNotEmpty()) {
            val idx = messages.size - 1
            messages[idx] = messages[idx].copy(text = text)
            notifyItemChanged(idx)
        }
    }

    fun clear() {
        val size = messages.size
        messages.clear()
        notifyItemRangeRemoved(0, size)
    }
}
