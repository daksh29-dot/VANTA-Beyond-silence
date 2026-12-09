package com.dakshdeep.bravemusic.ui.library;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.dakshdeep.bravemusic.R;
import com.dakshdeep.bravemusic.data.local.PlaylistEntity;

import java.util.ArrayList;
import java.util.List;

public class PlaylistAdapter extends RecyclerView.Adapter<PlaylistAdapter.PlaylistHolder> {

    public interface Listener {
        void onOpenPlaylist(@NonNull PlaylistEntity playlist);
        void onDeletePlaylist(@NonNull PlaylistEntity playlist);
    }

    private final List<PlaylistEntity> items = new ArrayList<>();
    private final Listener listener;

    public PlaylistAdapter(@NonNull Listener listener) {
        this.listener = listener;
    }

    public void submitList(List<PlaylistEntity> playlists) {
        items.clear();
        if (playlists != null) items.addAll(playlists);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public PlaylistHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_track, parent, false);
        return new PlaylistHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PlaylistHolder holder, int position) {
        PlaylistEntity p = items.get(position);
        holder.ivArt.setImageResource(R.drawable.ic_playlist);
        holder.tvTitle.setText(p.name);
        holder.tvSub.setText("Tap to open, play, or manage tracks");
        holder.btnRemove.setVisibility(View.VISIBLE);
        holder.btnRemove.setOnClickListener(v -> listener.onDeletePlaylist(p));
        holder.itemView.setOnClickListener(v -> listener.onOpenPlaylist(p));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class PlaylistHolder extends RecyclerView.ViewHolder {
        final ImageView ivArt;
        final TextView tvTitle;
        final TextView tvSub;
        final ImageButton btnRemove;

        PlaylistHolder(@NonNull View itemView) {
            super(itemView);
            ivArt = itemView.findViewById(R.id.iv_item_artwork);
            tvTitle = itemView.findViewById(R.id.tv_item_title);
            tvSub = itemView.findViewById(R.id.tv_item_artist);
            btnRemove = itemView.findViewById(R.id.btn_item_remove);
        }
    }
}
