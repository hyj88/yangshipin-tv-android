package com.yangshipin.tv

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView

class ChannelAdapter(
    private val onChannelSelected: (TvChannel) -> Unit,
    private val onItemFocused: (Int) -> Unit
) : RecyclerView.Adapter<ChannelAdapter.ChannelViewHolder>() {

    private var channels: List<TvChannel> = emptyList()
    private var playingChannelName: String = DefaultChannels.DEFAULT_CHANNEL.name
    private var pendingChannelName: String? = null

    fun submitList(
        newChannels: List<TvChannel>,
        playingName: String,
        pendingName: String?
    ) {
        channels = newChannels
        playingChannelName = playingName
        pendingChannelName = pendingName
        notifyDataSetChanged()
    }

    fun updateStatus(playingName: String, pendingName: String?) {
        playingChannelName = playingName
        pendingChannelName = pendingName
        notifyDataSetChanged()
    }

    fun indexOfChannel(name: String): Int {
        return channels.indexOfFirst { it.name.equals(name, ignoreCase = true) }
            .coerceAtLeast(0)
    }

    fun getItemAt(position: Int): TvChannel? {
        return channels.getOrNull(position)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChannelViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_channel, parent, false)
        return ChannelViewHolder(view)
    }

    override fun onBindViewHolder(holder: ChannelViewHolder, position: Int) {
        val channel = channels[position]
        val isPlaying = channel.name.equals(playingChannelName, ignoreCase = true)
        val isPending = pendingChannelName != null &&
            channel.name.equals(pendingChannelName, ignoreCase = true)
        holder.bind(channel, isPlaying, isPending)
    }

    override fun getItemCount(): Int = channels.size

    inner class ChannelViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvName: TextView = itemView.findViewById(R.id.tvChannelName)
        private val tvBadge: TextView = itemView.findViewById(R.id.tvChannelBadge)

        fun bind(channel: TvChannel, isPlaying: Boolean, isPending: Boolean) {
            val ctx = itemView.context
            tvName.text = channel.displayTitle
            itemView.isSelected = isPlaying

            when {
                isPending -> {
                    tvName.setTextColor(ContextCompat.getColor(ctx, R.color.text_primary))
                    tvBadge.text = ctx.getString(R.string.badge_pending)
                    tvBadge.setTextColor(ContextCompat.getColor(ctx, R.color.accent_red))
                    tvBadge.visibility = View.VISIBLE
                }
                isPlaying -> {
                    tvName.setTextColor(ContextCompat.getColor(ctx, R.color.accent_red))
                    tvBadge.text = ctx.getString(R.string.badge_playing)
                    tvBadge.setTextColor(ContextCompat.getColor(ctx, R.color.accent_red))
                    tvBadge.visibility = View.VISIBLE
                }
                else -> {
                    tvName.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
                    tvBadge.visibility = View.GONE
                }
            }

            itemView.setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus) {
                    tvName.setTextColor(ContextCompat.getColor(ctx, R.color.text_primary))
                    val pos = bindingAdapterPosition
                    if (pos != RecyclerView.NO_POSITION) {
                        onItemFocused(pos)
                    }
                } else {
                    val colorRes = if (isPlaying) R.color.accent_red else R.color.text_secondary
                    tvName.setTextColor(ContextCompat.getColor(ctx, colorRes))
                }
            }

            itemView.setOnClickListener {
                onChannelSelected(channel)
            }
        }
    }
}
