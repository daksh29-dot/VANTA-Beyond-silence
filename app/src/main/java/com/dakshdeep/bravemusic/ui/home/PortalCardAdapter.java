package com.dakshdeep.bravemusic.ui.home;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.dakshdeep.bravemusic.R;
import com.dakshdeep.bravemusic.data.local.BookmarkEntity;

import java.util.ArrayList;
import java.util.List;

public class PortalCardAdapter extends RecyclerView.Adapter<PortalCardAdapter.PortalHolder> {

    public interface OnPortalClickListener {
        void onPortalClick(@NonNull BookmarkEntity bookmark);
    }

    private static final int[][] GRADIENTS = {
            {Color.parseColor("#B71C1C"), Color.parseColor("#3B0D11")}, // YouTube Music crimson
            {Color.parseColor("#E65100"), Color.parseColor("#3E1B07")}, // SoundCloud amber
            {Color.parseColor("#1B5E20"), Color.parseColor("#0D2612")}, // Jamendo emerald
            {Color.parseColor("#006064"), Color.parseColor("#082428")}, // Radio teal
            {Color.parseColor("#4A148C"), Color.parseColor("#1D0B38")}, // Archive violet
            {Color.parseColor("#1A237E"), Color.parseColor("#0C1238")}  // Bandcamp indigo
    };

    private final List<BookmarkEntity> items = new ArrayList<>();
    private final OnPortalClickListener listener;

    public PortalCardAdapter(@NonNull OnPortalClickListener listener) {
        this.listener = listener;
    }

    public void submitList(List<BookmarkEntity> bookmarks) {
        items.clear();
        if (bookmarks != null) {
            items.addAll(bookmarks);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public PortalHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_portal_card, parent, false);
        return new PortalHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PortalHolder holder, int position) {
        BookmarkEntity bm = items.get(position);
        holder.tvTitle.setText(bm.title);
        holder.tvSubtitle.setText(bm.subtitle);
        holder.tvCategory.setText(bm.category.toUpperCase(java.util.Locale.US));

        int[] colors = GRADIENTS[position % GRADIENTS.length];
        GradientDrawable grad = new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors);
        holder.portalBg.setBackground(grad);

        holder.itemView.setOnClickListener(v -> listener.onPortalClick(bm));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class PortalHolder extends RecyclerView.ViewHolder {
        final LinearLayout portalBg;
        final TextView tvCategory;
        final TextView tvTitle;
        final TextView tvSubtitle;

        PortalHolder(@NonNull View itemView) {
            super(itemView);
            portalBg = itemView.findViewById(R.id.portal_bg);
            tvCategory = itemView.findViewById(R.id.tv_portal_category);
            tvTitle = itemView.findViewById(R.id.tv_portal_title);
            tvSubtitle = itemView.findViewById(R.id.tv_portal_subtitle);
        }
    }
}
