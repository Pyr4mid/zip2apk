package com.zip2apk;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;

import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends ArActivity {

    private final List<Project> all = new ArrayList<>();
    private final List<Project> shown = new ArrayList<>();
    private Adapter adapter;
    private TextView statCount, statSize, emptyTitle, emptySub;
    private View emptyState;
    private TextInputEditText search;
    private MaterialButton filterBtn, sortBtn;
    private String query = "";
    private String typeFilter = null;
    private int sortMode = 0;

    private ActivityResultLauncher<Intent> createBackup;
    private ActivityResultLauncher<Intent> openBackup;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        statCount = findViewById(R.id.statCount);
        statSize = findViewById(R.id.statSize);
        emptyState = findViewById(R.id.emptyState);
        emptyTitle = findViewById(R.id.emptyTitle);
        emptySub = findViewById(R.id.emptySub);
        search = findViewById(R.id.search);
        filterBtn = findViewById(R.id.filterBtn);
        sortBtn = findViewById(R.id.sortBtn);
        ImageButton more = findViewById(R.id.btnMore);
        MaterialButton add = findViewById(R.id.addBtn);

        RecyclerView list = findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new Adapter();
        list.setAdapter(adapter);

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                query = s == null ? "" : s.toString().trim();
                apply();
            }
        });

        filterBtn.setOnClickListener(v -> pickFilter());
        sortBtn.setOnClickListener(v -> pickSort());
        add.setOnClickListener(v -> startActivity(new Intent(this, ProjectEditActivity.class)));
        more.setOnClickListener(this::showMenu);

        createBackup = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), r -> {
            if (r.getResultCode() == RESULT_OK && r.getData() != null && r.getData().getData() != null) {
                writeBackup(r.getData().getData());
            }
        });
        openBackup = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), r -> {
            if (r.getResultCode() == RESULT_OK && r.getData() != null && r.getData().getData() != null) {
                readBackup(r.getData().getData());
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        reload();
    }

    private void reload() {
        all.clear();
        all.addAll(ProjectStore.load(this));
        apply();
    }

    private void apply() {
        shown.clear();
        String q = query.toLowerCase(new Locale("ar"));
        for (Project p : all) {
            if (typeFilter != null && !typeFilter.equals(p.type)) continue;
            if (!q.isEmpty()
                    && !p.name.toLowerCase(new Locale("ar")).contains(q)
                    && !p.desc.toLowerCase(new Locale("ar")).contains(q)) continue;
            shown.add(p);
        }
        if (sortMode == 0) {
            Collections.sort(shown, (a, b) -> Long.compare(b.addedAt, a.addedAt));
        } else if (sortMode == 1) {
            Collections.sort(shown, (a, b) -> Long.compare(a.addedAt, b.addedAt));
        } else {
            Collections.sort(shown, (a, b) -> a.name.compareToIgnoreCase(b.name));
        }
        adapter.notifyDataSetChanged();

        long total = 0;
        for (Project p : all) total += p.size;
        statCount.setText(String.valueOf(all.size()));
        statSize.setText(Fmt.size(total));

        filterBtn.setText(typeFilter == null ? getString(R.string.filter_all) : typeFilter);
        sortBtn.setText(getString(sortMode == 0 ? R.string.sort_newest
                : sortMode == 1 ? R.string.sort_oldest : R.string.sort_name));

        if (shown.isEmpty()) {
            emptyState.setVisibility(View.VISIBLE);
            if (all.isEmpty()) {
                emptyTitle.setText(R.string.empty_title);
                emptySub.setText(R.string.empty_sub);
            } else {
                emptyTitle.setText(R.string.no_results_title);
                emptySub.setText(R.string.no_results_sub);
            }
        } else {
            emptyState.setVisibility(View.GONE);
        }
    }

    private void pickFilter() {
        final String[] items = new String[ProjectStore.TYPES.length + 1];
        items[0] = getString(R.string.filter_all);
        System.arraycopy(ProjectStore.TYPES, 0, items, 1, ProjectStore.TYPES.length);
        int checked = 0;
        if (typeFilter != null) {
            for (int i = 0; i < ProjectStore.TYPES.length; i++) {
                if (ProjectStore.TYPES[i].equals(typeFilter)) checked = i + 1;
            }
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.filter_title)
                .setSingleChoiceItems(items, checked, (d, which) -> {
                    typeFilter = which == 0 ? null : ProjectStore.TYPES[which - 1];
                    d.dismiss();
                    apply();
                })
                .show();
    }

    private void pickSort() {
        String[] items = {
                getString(R.string.sort_newest),
                getString(R.string.sort_oldest),
                getString(R.string.sort_name)
        };
        new AlertDialog.Builder(this)
                .setTitle(R.string.sort_title)
                .setSingleChoiceItems(items, sortMode, (d, which) -> {
                    sortMode = which;
                    d.dismiss();
                    apply();
                })
                .show();
    }

    private void showMenu(View anchor) {
        PopupMenu pm = new PopupMenu(this, anchor);
        pm.getMenu().add(0, 1, 0, R.string.menu_backup);
        pm.getMenu().add(0, 2, 1, R.string.menu_restore);
        pm.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 1) startBackup();
            else startRestore();
            return true;
        });
        pm.show();
    }

    private void startBackup() {
        String name = "zip2apk-backup-" + new SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(new Date()) + ".zip";
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/zip");
        i.putExtra(Intent.EXTRA_TITLE, name);
        try {
            createBackup.launch(i);
        } catch (Exception e) {
            Toast.makeText(this, R.string.backup_failed, Toast.LENGTH_LONG).show();
        }
    }

    private void startRestore() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "application/zip", "application/x-zip-compressed", "application/octet-stream"});
        try {
            openBackup.launch(i);
        } catch (Exception e) {
            Toast.makeText(this, R.string.restore_failed, Toast.LENGTH_LONG).show();
        }
    }

    private AlertDialog busy(int msg) {
        AlertDialog d = new AlertDialog.Builder(this).setMessage(msg).setCancelable(false).create();
        d.show();
        return d;
    }

    private void writeBackup(Uri target) {
        AlertDialog d = busy(R.string.backup_working);
        new Thread(() -> {
            String error = null;
            try (OutputStream out = getContentResolver().openOutputStream(target)) {
                if (out == null) throw new Exception("no stream");
                Backup.export(MainActivity.this, out);
            } catch (Exception e) {
                error = String.valueOf(e.getMessage());
            }
            final String err = error;
            runOnUiThread(() -> {
                d.dismiss();
                Toast.makeText(this, err == null ? R.string.backup_ok : R.string.backup_failed, Toast.LENGTH_LONG).show();
            });
        }).start();
    }

    private void readBackup(Uri source) {
        AlertDialog d = busy(R.string.backup_working);
        new Thread(() -> {
            int count = -1;
            try (InputStream in = getContentResolver().openInputStream(source)) {
                if (in == null) throw new Exception("no stream");
                count = Backup.importFrom(MainActivity.this, in);
            } catch (Exception ignored) {
            }
            final int c = count;
            runOnUiThread(() -> {
                d.dismiss();
                if (c >= 0) {
                    Toast.makeText(this, getString(R.string.restore_ok, c), Toast.LENGTH_LONG).show();
                    reload();
                } else {
                    Toast.makeText(this, R.string.restore_failed, Toast.LENGTH_LONG).show();
                }
            });
        }).start();
    }

    private static final int[] PALETTE = {
            Color.parseColor("#1F6FEB"), Color.parseColor("#0E9384"), Color.parseColor("#B54708"),
            Color.parseColor("#6941C6"), Color.parseColor("#C11574"), Color.parseColor("#175CD3")
    };

    static GradientDrawable bubble(String name, float radiusDp, android.content.Context c) {
        GradientDrawable g = new GradientDrawable();
        int idx = Math.abs(name.hashCode()) % PALETTE.length;
        g.setColor(PALETTE[idx]);
        float r = radiusDp * c.getResources().getDisplayMetrics().density;
        g.setCornerRadius(r);
        return g;
    }

    class Adapter extends RecyclerView.Adapter<Adapter.VH> {

        class VH extends RecyclerView.ViewHolder {
            ImageView cover;
            TextView letter, name, meta, type;
            MaterialCardView card;

            VH(MaterialCardView c) {
                super(c);
                card = c;
                cover = c.findViewById(R.id.cover);
                letter = c.findViewById(R.id.letter);
                name = c.findViewById(R.id.name);
                meta = c.findViewById(R.id.meta);
                type = c.findViewById(R.id.type);
            }
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            MaterialCardView c = (MaterialCardView) getLayoutInflater()
                    .inflate(R.layout.item_project, parent, false);
            return new VH(c);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            final Project p = shown.get(position);
            h.name.setText(p.name);
            h.meta.setText(Fmt.size(p.size) + " • " + Fmt.date(p.addedAt));
            h.type.setText(p.type);
            GradientDrawable chip = new GradientDrawable();
            chip.setColor(Color.parseColor("#EAF2FF"));
            chip.setCornerRadius(30f * getResources().getDisplayMetrics().density);
            h.type.setBackground(chip);
            h.type.setPadding(dp(8), dp(3), dp(8), dp(3));

            android.graphics.Bitmap bmp = p.hasCover ? Fmt.cover(ProjectStore.coverOf(MainActivity.this, p.id), 160) : null;
            if (bmp != null) {
                h.cover.setImageBitmap(bmp);
                h.cover.setVisibility(View.VISIBLE);
                h.letter.setVisibility(View.GONE);
            } else {
                h.cover.setVisibility(View.GONE);
                h.letter.setVisibility(View.VISIBLE);
                String first = p.name.isEmpty() ? "؟" : p.name.substring(0, 1);
                h.letter.setText(first);
                h.letter.setBackground(bubble(p.name, 14, MainActivity.this));
            }
            h.card.setOnClickListener(v -> {
                Intent i = new Intent(MainActivity.this, ProjectDetailActivity.class);
                i.putExtra("id", p.id);
                startActivity(i);
            });
        }

        @Override
        public int getItemCount() {
            return shown.size();
        }
    }

    int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
