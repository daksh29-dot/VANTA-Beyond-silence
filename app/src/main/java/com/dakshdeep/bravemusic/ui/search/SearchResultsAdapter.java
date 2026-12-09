package com.dakshdeep.bravemusic.ui.search;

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
import com.dakshdeep.bravemusic.data.local.BookmarkEntity;
import com.dakshdeep.bravemusic.data.local.TrackEntity;
import com.dakshdeep.bravemusic.utils.ArtworkLoader;
import com.dakshdeep.bravemusic.utils.ThemePaletteExtractor;

import java.util.ArrayList;
import java.util.List;

public class SearchResultsAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int TYPE_HEADER = 0;
    private static final int TYPE_TRACK = 1;
    private static final int TYPE_BOOKMARK = 2;

    public interface Listener {
        void onTrackClick(@NonNull TrackEntity track);
        void onBookmarkClick(@NonNull BookmarkEntity bookmark);
    }

    public static class Row {
        final int type;
        @Nullable final String headerTitle;
        final int count;
        @Nullable final TrackEntity track;
        @Nullable final BookmarkEntity bookmark;

        private Row(int type, @Nullable String headerTitle, int count,
                    @Nullable TrackEntity track, @Nullable BookmarkEntity bookmark) {
            this.type = type;
            this.headerTitle = headerTitle;
            this.count = count;
            this.track = track;
            this.bookmark = bookmark;
        }

        public static Row header(@NonNull String title, int count) {
            return new Row(TYPE_HEADER, title, count, null, null);
        }

        public static Row track(@NonNull TrackEntity track) {
            return new Row(TYPE_TRACK, null, 0, track, null);
        }

        public static Row bookmark(@NonNull BookmarkEntity bookmark) {
            return new Row(TYPE_BOOKMARK, null, 0, null, bookmark);
        }
    }

    private final List<Row> rows = new ArrayList<>();
    @Nullable private final Listener listener;

    public SearchResultsAdapter(@Nullable Listener listener) {
        this.listener = listener;
    }

    public void submitRows(@NonNull List<Row> newRows) {
        rows.clear();
        rows.addAll(newRows);
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        return rows.get(position).type;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_HEADER) {
            View v = inflater.inflate(R.layout.item_search_header, parent, false);
            return new HeaderHolder(v);
        }
        View v = inflater.inflate(R.layout.item_track, parent, false);
        return new ItemHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Row row = rows.get(position);
        if (holder instanceof HeaderHolder && row.headerTitle != null) {
            HeaderHolder hh = (HeaderHolder) holder;
            hh.tvTitle.setText(row.headerTitle);
            hh.tvCount.setText(String.valueOf(row.count));
        } else if (holder instanceof ItemHolder && row.track != null) {
            ItemHolder ih = (ItemHolder) holder;
            TrackEntity track = row.track;
            ih.tvTitle.setText(track.title);
            StringBuilder subtitle = new StringBuilder(track.artist);
            if (!track.album.isEmpty()) subtitle.append(" • ").append(track.album);
            if (track.durationMs > 0) subtitle.append(" • ").append(ThemePaletteExtractor.formatDuration(track.durationMs));
            ih.tvArtist.setText(subtitle.toString());
            ArtworkLoader.loadInto(ih.itemView.getContext(), track.artworkUri, ih.ivArtwork);
            ih.btnRemove.setVisibility(View.GONE);
            ih.itemView.setOnClickListener(v -> {
                if (listener != null) listener.onTrackClick(track);
            });
        } else if (holder instanceof ItemHolder && row.bookmark != null) {
            ItemHolder ih = (ItemHolder) holder;
            BookmarkEntity bm = row.bookmark;
            ih.tvTitle.setText(bm.title);
            ih.tvArtist.setText(bm.category + " • " + bm.url);
            ih.ivArtwork.setImageResource(R.drawable.ic_web);
            ih.btnRemove.setVisibility(View.GONE);
            ih.itemView.setOnClickListener(v -> {
                if (listener != null) listener.onBookmarkClick(bm);
            });
        }
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    static class HeaderHolder extends RecyclerView.ViewHolder {
        final TextView tvTitle;
        final TextView tvCount;

        HeaderHolder(@NonNull View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tv_section_header);
            tvCount = itemView.findViewById(R.id.tv_section_count);
        }
    }

    static class ItemHolder extends RecyclerView.ViewHolder {
        final ImageView ivArtwork;
        final TextView tvTitle;
        final TextView tvArtist;
        final ImageButton btnRemove;

        ItemHolder(@NonNull View itemView) {
            super(itemView);
            ivArtwork = itemView.findViewById(R.id.iv_item_artwork);
            tvTitle = itemView.findViewById(R.id.tv_item_title);
            tvArtist = itemView.findViewById(R.id.tv_item_artist);
            btnRemove = itemView.findViewById(R.id.btn_item_remove);
        }
    }
}
