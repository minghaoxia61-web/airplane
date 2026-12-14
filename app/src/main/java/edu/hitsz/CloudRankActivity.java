package edu.hitsz;

import android.app.AlertDialog;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import edu.hitsz.network.CloudRankClient;
import edu.hitsz.network.CloudRankEntry;
import edu.hitsz.network.NetworkConfig;

/**
 * 实验五：云排行榜页面。
 */
public class CloudRankActivity extends AppCompatActivity {

    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private EditText etHost;
    private EditText etPort;
    private ListView listView;
    private TextView tvEmpty;
    private ArrayAdapter<String> adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cloud_rank);

        etHost = findViewById(R.id.et_cloud_host);
        etPort = findViewById(R.id.et_cloud_port);
        listView = findViewById(R.id.lv_cloud_rank);
        tvEmpty = findViewById(R.id.tv_cloud_empty);

        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1,
                new ArrayList<>());
        listView.setAdapter(adapter);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_refresh).setOnClickListener(v -> loadRanks());
        findViewById(R.id.btn_upload_cloud).setOnClickListener(v -> showUploadDialog());

        loadRanks();
    }

    private void loadRanks() {
        ServerAddress address = readAddress();
        if (address == null) {
            return;
        }
        tvEmpty.setText(R.string.cloud_loading);
        tvEmpty.setVisibility(View.VISIBLE);
        adapter.clear();
        adapter.notifyDataSetChanged();

        ioExecutor.execute(() -> {
            try {
                List<CloudRankEntry> ranks =
                        CloudRankClient.fetchRanks(address.host, address.port);
                mainHandler.post(() -> renderRanks(ranks));
            } catch (Exception e) {
                mainHandler.post(() -> {
                    tvEmpty.setText(R.string.cloud_load_failed);
                    tvEmpty.setVisibility(View.VISIBLE);
                    Toast.makeText(this, R.string.cloud_load_failed,
                            Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void renderRanks(List<CloudRankEntry> ranks) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        adapter.clear();
        for (int i = 0; i < ranks.size(); i++) {
            CloudRankEntry entry = ranks.get(i);
            adapter.add(String.format(Locale.getDefault(), "%d.  %s    %d",
                    i + 1, entry.getName(), entry.getScore()));
        }
        adapter.notifyDataSetChanged();
        tvEmpty.setVisibility(ranks.isEmpty() ? View.VISIBLE : View.GONE);
        if (ranks.isEmpty()) {
            tvEmpty.setText(R.string.cloud_empty);
        }
    }

    private void showUploadDialog() {
        ServerAddress address = readAddress();
        if (address == null) {
            return;
        }
        View view = LayoutInflater.from(this)
                .inflate(R.layout.dialog_add_record, null);
        EditText etName = view.findViewById(R.id.et_player_name);
        EditText etScore = view.findViewById(R.id.et_score);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.cloud_upload)
                .setView(view)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, null)
                .create();

        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String name = etName.getText().toString().trim();
                    if (name.isEmpty()) {
                        name = getString(R.string.default_player_name);
                    }
                    int score;
                    try {
                        score = Integer.parseInt(etScore.getText().toString().trim());
                    } catch (NumberFormatException e) {
                        Toast.makeText(this, R.string.invalid_score,
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    dialog.dismiss();
                    uploadRank(address, name, score);
                }));
        dialog.show();
    }

    private void uploadRank(ServerAddress address, String name, int score) {
        ioExecutor.execute(() -> {
            try {
                CloudRankClient.uploadRank(address.host, address.port, name, score);
                mainHandler.post(() -> {
                    Toast.makeText(this, R.string.cloud_upload_success,
                            Toast.LENGTH_SHORT).show();
                    loadRanks();
                });
            } catch (Exception e) {
                mainHandler.post(() -> Toast.makeText(this,
                        R.string.cloud_upload_failed, Toast.LENGTH_SHORT).show());
            }
        });
    }

    private ServerAddress readAddress() {
        String host = etHost.getText().toString().trim();
        if (host.isEmpty()) {
            Toast.makeText(this, R.string.invalid_server_host, Toast.LENGTH_SHORT).show();
            return null;
        }
        int port;
        try {
            port = Integer.parseInt(etPort.getText().toString().trim());
        } catch (NumberFormatException e) {
            Toast.makeText(this, R.string.invalid_server_port, Toast.LENGTH_SHORT).show();
            return null;
        }
        if (port <= 0 || port > 65535) {
            Toast.makeText(this, R.string.invalid_server_port, Toast.LENGTH_SHORT).show();
            return null;
        }
        return new ServerAddress(host, port);
    }

    @Override
    protected void onDestroy() {
        mainHandler.removeCallbacksAndMessages(null);
        ioExecutor.shutdownNow();
        super.onDestroy();
    }

    private static final class ServerAddress {
        private final String host;
        private final int port;

        private ServerAddress(String host, int port) {
            this.host = host;
            this.port = port;
        }
    }
}