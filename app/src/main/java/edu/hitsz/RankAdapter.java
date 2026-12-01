package edu.hitsz;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import edu.hitsz.dao.ScoreRecord;

/**
 * 排行榜 ListView 的自定义适配器，负责行视图复用与删除事件。
 */
public class RankAdapter extends BaseAdapter {

    public interface OnDeleteClickListener {
        void onDelete(ScoreRecord record);
    }

    private final LayoutInflater inflater;
    private final List<ScoreRecord> records = new ArrayList<>();
    private final OnDeleteClickListener deleteClickListener;

    public RankAdapter(Context context, OnDeleteClickListener deleteClickListener) {
        this.inflater = LayoutInflater.from(context);
        this.deleteClickListener = deleteClickListener;
    }

    public void setData(List<ScoreRecord> newRecords) {
        records.clear();
        if (newRecords != null) {
            records.addAll(newRecords);
        }
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return records.size();
    }

    @Override
    public ScoreRecord getItem(int position) {
        return records.get(position);
    }

    @Override
    public long getItemId(int position) {
        return getItem(position).getId();
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        ViewHolder holder;
        if (convertView == null) {
            convertView = inflater.inflate(R.layout.item_rank, parent, false);
            holder = new ViewHolder(convertView);
            convertView.setTag(holder);
        } else {
            holder = (ViewHolder) convertView.getTag();
        }

        ScoreRecord record = getItem(position);
        int rank = position + 1;
        holder.tvRankNumber.setText(String.valueOf(rank));
        holder.tvPlayerName.setText(record.getPlayerName());
        holder.tvScore.setText(String.valueOf(record.getScore()));
        convertView.setBackgroundResource(rank == 1
                ? R.drawable.bg_rank_item_first
                : R.drawable.bg_rank_item);
        holder.btnDelete.setOnClickListener(v -> deleteClickListener.onDelete(record));
        return convertView;
    }

    private static final class ViewHolder {
        private final TextView tvRankNumber;
        private final TextView tvPlayerName;
        private final TextView tvScore;
        private final Button btnDelete;

        private ViewHolder(View root) {
            tvRankNumber = root.findViewById(R.id.tv_rank_number);
            tvPlayerName = root.findViewById(R.id.tv_player_name);
            tvScore = root.findViewById(R.id.tv_score);
            btnDelete = root.findViewById(R.id.btn_delete);
        }
    }
}