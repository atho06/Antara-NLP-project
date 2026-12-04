package com.antara.app;

import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.antara.app.BuildConfig;
import com.antara.app.utils.DeveloperStatsHelper;
import com.antara.app.utils.ThemeHelper;

public class AboutActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeHelper.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_about);

        ImageButton btnBack = findViewById(R.id.btn_about_back);
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        TextView tvAboutVersion = findViewById(R.id.tv_about_version);
        if (tvAboutVersion != null) {
            tvAboutVersion.setText("Antara • Version " + BuildConfig.VERSION_NAME + "\nPrivate AI reflection companion");
            tvAboutVersion.setOnClickListener(v -> DeveloperStatsHelper.onVersionTapped(AboutActivity.this));
        }
    }
}
