package com.dakshdeep.bravemusic.ui.library;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.dakshdeep.bravemusic.R;
import com.dakshdeep.bravemusic.models.VideoItem;
import com.dakshdeep.bravemusic.utils.ThemePaletteExtractor;

import java.util.ArrayList;
import java.util.List;

public class VideoListAdapter extends RecyclerView.Adapter<VideoListAdapter.VideoHolder> {

    public interface OnVideoClickListener {
        void onVideoClick(@NonNull VideoItem video);
    }

    private final List<VideoItem> items = new ArrayList<>();
    private final OnVideoClickListener listener;

    public VideoListAdapter(@NonNull OnVideoClickListener listener) {
        this.listener = listener;
    }

    public void submitList(List<VideoItem> videos) {
        items.clear();
        if (videos != null) items.addAll(videos);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VideoHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_track, parent, false);
        return new VideoHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VideoHolder holder, int position) {
        VideoItem video = items.get(position);
        holder.ivArt.setImageResource(R.drawable.ic_video);
        holder.tvTitle.setText(video.title);
        long mb = Math.max(1L, video.sizeBytes / (1024L * 1024L));
        String dur = video.durationMs > 0 ? ThemePaletteExtractor.formatDuration(video.durationMs) + " • " : "";
        holder.tvSub.setText(dur + mb + " MB • Native Video");
        holder.itemView.setOnClickListener(v -> listener.onVideoClick(video));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VideoHolder extends RecyclerView.ViewHolder {
        final ImageView ivArt;
        final TextView tvTitle;
        final TextView tvSub;

        VideoHolder(@NonNull View itemView) {
            super(itemView);
            ivArt = itemView.findViewById(R.id.iv_item_artwork);
            tvTitle = itemView.findViewById(R.id.tv_item_title);
            tvSub = itemView.findViewById(R.id.tv_item_artist);
        }
    }
}
