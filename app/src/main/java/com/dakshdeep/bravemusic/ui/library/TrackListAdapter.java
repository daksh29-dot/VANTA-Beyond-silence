package com.dakshdeep.bravemusic.ui.library;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

import com.dakshdeep.bravemusic.R;
import com.dakshdeep.bravemusic.data.local.TrackEntity;
import com.dakshdeep.bravemusic.utils.ArtworkLoader;
import com.dakshdeep.bravemusic.utils.ThemePaletteExtractor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class TrackListAdapter extends RecyclerView.Adapter<TrackListAdapter.TrackViewHolder> {

    public interface OnRemoveClickListener {
        void onRemove(@NonNull TrackEntity track);
    }

    public interface OnTrackClickListener {
        void onTrackClick(@NonNull TrackEntity track, int position);
    }

    public interface OnAddClickListener {
        void onAdd(@NonNull TrackEntity track);
    }

    private final List<TrackEntity> items = new ArrayList<>();
    private final boolean showRemoveButton;
    @Nullable private final OnRemoveClickListener removeListener;
    @Nullable private OnTrackClickListener trackClickListener;
    @Nullable private OnAddClickListener addClickListener;

    public TrackListAdapter(boolean showRemoveButton, @Nullable OnRemoveClickListener removeListener) {
        this.showRemoveButton = showRemoveButton;
        this.removeListener = removeListener;
    }

    public void setOnTrackClickListener(@Nullable OnTrackClickListener listener) {
        this.trackClickListener = listener;
    }

    public void setOnAddClickListener(@Nullable OnAddClickListener listener) {
        this.addClickListener = listener;
    }

    @NonNull
    public List<TrackEntity> getItems() {
        return Collections.unmodifiableList(items);
    }

    public void submitList(@Nullable List<TrackEntity> tracks) {
        items.clear();
        if (tracks != null) {
            items.addAll(tracks);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public TrackViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_track, parent, false);
        return new TrackViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull TrackViewHolder holder, int position) {
        TrackEntity track = items.get(position);
        holder.tvTitle.setText(track.title);
        StringBuilder subtitle = new StringBuilder(track.artist);
        if (track.durationMs > 0) {
            subtitle.append(" • ").append(ThemePaletteExtractor.formatDuration(track.durationMs));
        }
        if ("LOCAL".equals(track.sourceType)) {
            subtitle.append(" • On Device");
        } else if ("DIRECT_STREAM".equals(track.sourceType)) {
            subtitle.append(" • Stream");
        }
        holder.tvArtist.setText(subtitle.toString());

        ArtworkLoader.loadInto(holder.itemView.getContext(), track.artworkUri, holder.ivArtwork);

        holder.itemView.setOnClickListener(v -> {
            if (trackClickListener != null) {
                int pos = holder.getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) {
                    trackClickListener.onTrackClick(items.get(pos), pos);
                }
            }
        });

        if (addClickListener != null) {
            holder.btnAdd.setVisibility(View.VISIBLE);
            holder.btnAdd.setOnClickListener(v -> addClickListener.onAdd(track));
        } else {
            holder.btnAdd.setVisibility(View.GONE);
        }

        if (showRemoveButton && removeListener != null) {
            holder.btnRemove.setVisibility(View.VISIBLE);
            holder.btnRemove.setOnClickListener(v -> removeListener.onRemove(track));
        } else {
            holder.btnRemove.setVisibility(View.GONE);
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class TrackViewHolder extends RecyclerView.ViewHolder {
        final ImageView ivArtwork;
        final TextView tvTitle;
        final TextView tvArtist;
        final ImageButton btnAdd;
        final ImageButton btnRemove;

        TrackViewHolder(@NonNull View itemView) {
            super(itemView);
            ivArtwork = itemView.findViewById(R.id.iv_item_artwork);
            tvTitle = itemView.findViewById(R.id.tv_item_title);
            tvArtist = itemView.findViewById(R.id.tv_item_artist);
            btnAdd = itemView.findViewById(R.id.btn_item_add);
            btnRemove = itemView.findViewById(R.id.btn_item_remove);
        }
    }
}
