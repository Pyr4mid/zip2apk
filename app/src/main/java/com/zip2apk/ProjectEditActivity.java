package com.zip2apk;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;

import java.io.InputStream;

public class ProjectEditActivity extends ArActivity {

    private Project editing;
    private Uri zipUri = null;
    private Uri coverUri = null;
    private String zipName = null;

    private TextInputEditText eName, eDesc;
    private MaterialAutoCompleteTextView eType;
    private TextView eZipName, eTitle;
    private ImageView coverPreview;
    private MaterialButton pickZipBtn, pickCoverBtn;
    private View progress;

    private ActivityResultLauncher<Intent> pickZip, pickCover;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit);

        eName = findViewById(R.id.eName);
        eDesc = findViewById(R.id.eDesc);
        eType = findViewById(R.id.eType);
        eZipName = findViewById(R.id.eZipName);
        eTitle = findViewById(R.id.eTitle);
        coverPreview = findViewById(R.id.coverPreview);
        pickZipBtn = findViewById(R.id.pickZipBtn);
        pickCoverBtn = findViewById(R.id.pickCoverBtn);
        progress = findViewById(R.id.progress);

        eType.setSimpleItems(ProjectStore.TYPES);

        pickZip = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), r -> {
            if (r.getResultCode() == RESULT_OK && r.getData() != null && r.getData().getData() != null) {
                Uri u = r.getData().getData();
                if (!looksLikeZip(u)) {
                    Toast.makeText(this, R.string.err_zip, Toast.LENGTH_LONG).show();
                    return;
                }
                zipUri = u;
                zipName = ProjectStore.displayName(this, u);
                eZipName.setText(zipName);
                pickZipBtn.setText(R.string.change_zip);
            }
        });

        pickCover = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), r -> {
            if (r.getResultCode() == RESULT_OK && r.getData() != null && r.getData().getData() != null) {
                coverUri = r.getData().getData();
                Bitmap bm = preview(coverUri);
                if (bm != null) {
                    coverPreview.setImageBitmap(bm);
                    coverPreview.setVisibility(View.VISIBLE);
                    pickCoverBtn.setText(R.string.change_cover);
                }
            }
        });

        pickZipBtn.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                    "application/zip", "application/x-zip-compressed", "application/octet-stream"});
            pickZip.launch(i);
        });

        pickCoverBtn.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_GET_CONTENT);
            i.setType("image/*");
            pickCover.launch(i);
        });

        findViewById(R.id.cancelBtn).setOnClickListener(v -> finish());
        findViewById(R.id.saveBtn).setOnClickListener(v -> save());

        String id = getIntent().getStringExtra("id");
        if (id != null) {
            editing = ProjectStore.find(this, id);
        }
        if (editing != null) {
            eTitle.setText(R.string.edit_project);
            eName.setText(editing.name);
            eDesc.setText(editing.desc);
            eType.setText(editing.type, false);
            eZipName.setText(editing.fileName + " • " + Fmt.size(editing.size));
            pickZipBtn.setText(R.string.change_zip);
            pickCoverBtn.setText(editing.hasCover ? R.string.change_cover : R.string.pick_cover);
            if (editing.hasCover) {
                Bitmap bm = Fmt.cover(ProjectStore.coverOf(this, editing.id), 300);
                if (bm != null) {
                    coverPreview.setImageBitmap(bm);
                    coverPreview.setVisibility(View.VISIBLE);
                }
            }
        } else {
            eType.setText(ProjectStore.TYPES[0], false);
        }
    }

    private boolean looksLikeZip(Uri u) {
        try (InputStream in = getContentResolver().openInputStream(u)) {
            if (in == null) return false;
            byte[] b = new byte[4];
            int n = in.read(b);
            return n == 4 && b[0] == 'P' && b[1] == 'K';
        } catch (Exception e) {
            return false;
        }
    }

    private Bitmap preview(Uri u) {
        try {
            BitmapFactory.Options probe = new BitmapFactory.Options();
            probe.inJustDecodeBounds = true;
            try (InputStream in = getContentResolver().openInputStream(u)) {
                BitmapFactory.decodeStream(in, null, probe);
            }
            int s = 1;
            while (probe.outWidth / (s * 2) >= 300 && probe.outHeight / (s * 2) >= 300) s *= 2;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = s;
            try (InputStream in = getContentResolver().openInputStream(u)) {
                return BitmapFactory.decodeStream(in, null, o);
            }
        } catch (Exception e) {
            return null;
        }
    }

    private void save() {
        final String name = eName.getText() == null ? "" : eName.getText().toString().trim();
        final String desc = eDesc.getText() == null ? "" : eDesc.getText().toString().trim();
        String type = eType.getText() == null ? "" : eType.getText().toString().trim();
        if (type.isEmpty()) type = ProjectStore.TYPES[0];
        if (name.isEmpty()) {
            Toast.makeText(this, R.string.err_name, Toast.LENGTH_LONG).show();
            return;
        }
        if (editing == null && zipUri == null) {
            Toast.makeText(this, R.string.err_zip, Toast.LENGTH_LONG).show();
            return;
        }

        final String fType = type;
        final String fileName = zipName != null ? zipName
                : (editing != null ? editing.fileName : "project.zip");

        progress.setVisibility(View.VISIBLE);
        AlertDialog d = new AlertDialog.Builder(this).setMessage(R.string.saving).setCancelable(false).create();
        d.show();

        final Project target = editing;
        new Thread(() -> {
            String error = null;
            try {
                if (target == null) {
                    ProjectStore.add(ProjectEditActivity.this, name, desc, fType, fileName, zipUri, coverUri);
                } else {
                    target.name = name;
                    target.desc = desc;
                    target.type = fType;
                    if (zipUri != null) target.fileName = fileName;
                    ProjectStore.update(ProjectEditActivity.this, target, zipUri, coverUri);
                }
            } catch (Exception e) {
                error = String.valueOf(e.getMessage());
            }
            final String err = error;
            runOnUiThread(() -> {
                progress.setVisibility(View.GONE);
                d.dismiss();
                if (err == null) {
                    Toast.makeText(this, R.string.saved, Toast.LENGTH_SHORT).show();
                    finish();
                } else {
                    Toast.makeText(this, R.string.save_failed, Toast.LENGTH_LONG).show();
                }
            });
        }).start();
    }
}
