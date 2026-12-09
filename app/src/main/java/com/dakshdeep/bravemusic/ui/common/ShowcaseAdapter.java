package com.dakshdeep.bravemusic.ui.common;

import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.dakshdeep.bravemusic.R;
import com.dakshdeep.bravemusic.data.repository.MediaCatalog;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;

public class ShowcaseAdapter extends RecyclerView.Adapter<ShowcaseAdapter.Holder> {

    public enum Style {
        CONTINUE_WIDE,
        SQUARE_MEDIA,
        VIDEO_POSTER,
        FEATURED_BANNER
    }

    public interface OnItemClickListener {
        void onItemClick(@NonNull MediaCatalog.ShowcaseItem item);
    }

    private final Style style;
    private final List<MediaCatalog.ShowcaseItem> items = new ArrayList<>();
    private final OnItemClickListener listener;

    public ShowcaseAdapter(@NonNull Style style, @NonNull OnItemClickListener listener) {
        this.style = style;
        this.listener = listener;
    }

    public void submitList(List<MediaCatalog.ShowcaseItem> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inf = LayoutInflater.from(parent.getContext());
        int layout;
        switch (style) {
            case CONTINUE_WIDE:
                layout = R.layout.item_continue_card;
                break;
            case VIDEO_POSTER:
                layout = R.layout.item_video_poster;
                break;
            case FEATURED_BANNER:
                layout = R.layout.item_featured_banner;
                break;
            case SQUARE_MEDIA:
            default:
                layout = R.layout.item_media_square;
                break;
        }
        return new Holder(inf.inflate(layout, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        MediaCatalog.ShowcaseItem item = items.get(position);
        GradientDrawable grad = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{item.colorStart, item.colorEnd}
        );

        switch (style) {
            case CONTINUE_WIDE:
                h.itemView.findViewById(R.id.card_bg_container).setBackground(grad);
                ((TextView) h.itemView.findViewById(R.id.tv_continue_source)).setText(item.sourceLabel);
                ((TextView) h.itemView.findViewById(R.id.tv_continue_title)).setText(item.title);
                ((TextView) h.itemView.findViewById(R.id.tv_continue_subtitle)).setText(item.subtitle);
                ((ProgressBar) h.itemView.findViewById(R.id.pb_continue_progress)).setProgress(item.progressPercent);
                break;
            case SQUARE_MEDIA:
                h.itemView.findViewById(R.id.square_bg_container).setBackground(grad);
                ((TextView) h.itemView.findViewById(R.id.tv_square_title)).setText(item.title);
                ((TextView) h.itemView.findViewById(R.id.tv_square_subtitle)).setText(item.subtitle);
                break;
            case VIDEO_POSTER:
                h.itemView.findViewById(R.id.poster_bg_container).setBackground(grad);
                ((TextView) h.itemView.findViewById(R.id.tv_poster_badge)).setText(item.sourceLabel);
                ((TextView) h.itemView.findViewById(R.id.tv_poster_title)).setText(item.title);
                ((TextView) h.itemView.findViewById(R.id.tv_poster_subtitle)).setText(item.subtitle);
                break;
            case FEATURED_BANNER:
                h.itemView.findViewById(R.id.banner_bg_container).setBackground(grad);
                ((TextView) h.itemView.findViewById(R.id.tv_banner_badge)).setText(item.sourceLabel);
                ((TextView) h.itemView.findViewById(R.id.tv_banner_title)).setText(item.title);
                ((TextView) h.itemView.findViewById(R.id.tv_banner_subtitle)).setText(item.subtitle);
                MaterialButton playBtn = h.itemView.findViewById(R.id.btn_banner_play);
                playBtn.setOnClickListener(v -> listener.onItemClick(item));
                break;
        }

        h.itemView.setOnClickListener(v -> listener.onItemClick(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        Holder(@NonNull View itemView) {
            super(itemView);
        }
    }
}
