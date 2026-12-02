package com.antara.app;

import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.antara.app.data.AntaraDatabaseHelper;
import com.antara.app.data.CloudSyncManager;
import com.antara.app.data.SessionManager;
import com.antara.app.models.UserProfile;
import com.antara.app.utils.EmergencyContactHelper;
import com.antara.app.utils.ThemeHelper;

public class HumanSupportActivity extends AppCompatActivity {

    private SessionManager sessionManager;
    private AntaraDatabaseHelper dbHelper;
    private long userId;
    private UserProfile userProfile;

    private TextView tvTrustedContactSub;
    private Button btnTrustedContact;
    private Button btnCallEmergency;
    private Button btnCallTeleManas;
    private TextView tvTeleManasAlt;
    private Button btnCallVandrevala;
    private Button btnReturnSpace;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeHelper.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_human_support);

        sessionManager = new SessionManager(this);
        dbHelper = new AntaraDatabaseHelper(this);
        userId = sessionManager.getUserId();

        tvTrustedContactSub = findViewById(R.id.tv_trusted_contact_sub);
        btnTrustedContact = findViewById(R.id.btn_trusted_contact);
        btnCallEmergency = findViewById(R.id.btn_call_emergency);
        btnCallTeleManas = findViewById(R.id.btn_call_tele_manas);
        tvTeleManasAlt = findViewById(R.id.tv_tele_manas_alt);
        btnCallVandrevala = findViewById(R.id.btn_call_vandrevala);
        btnReturnSpace = findViewById(R.id.btn_return_space);

        // Emergency services 112
        btnCallEmergency.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialPhone("112");
            }
        });

        // Tele-MANAS 14416
        btnCallTeleManas.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialPhone("14416");
            }
        });

        // Tele-MANAS alternative toll free
        tvTeleManasAlt.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialPhone("18008914416");
            }
        });

        // Vandrevala Foundation
        btnCallVandrevala.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialPhone("+919999666555");
            }
        });

        // Return to my space
        btnReturnSpace.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        loadTrustedContact();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadTrustedContact();
    }

    private void loadTrustedContact() {
        userProfile = dbHelper.getUserProfile(userId);
        if (userProfile != null && userProfile.trustedContactPhone != null && !userProfile.trustedContactPhone.trim().isEmpty()) {
            String name = userProfile.trustedContactName.isEmpty() ? "Trusted contact" : userProfile.trustedContactName;
            tvTrustedContactSub.setText("Your priority support contact: " + name + " (" + userProfile.trustedContactPhone + ").");
            btnTrustedContact.setText("Call " + name);
            btnTrustedContact.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dialPhone(userProfile.trustedContactPhone.trim());
                }
            });
        } else {
            tvTrustedContactSub.setText("Calling someone you trust is often the best first step. You haven't added an emergency contact yet — add someone you feel safe with.");
            btnTrustedContact.setText("Add an emergency contact");
            btnTrustedContact.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    EmergencyContactHelper.verifyUserEmailBeforeAction(
                            HumanSupportActivity.this,
                            sessionManager.getUserEmail(),
                            "emergency contact",
                            new Runnable() {
                                @Override
                                public void run() {
                                    showAddContactDialog();
                                }
                            }
                    );
                }
            });
        }
    }

    private void showAddContactDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Add trusted contact");

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_contact, null, false);
        final EditText etName = dialogView.findViewById(R.id.et_contact_name);
        final EditText etPhone = dialogView.findViewById(R.id.et_contact_phone);
        final EditText etEmail = dialogView.findViewById(R.id.et_contact_email);

        if (userProfile != null) {
            etName.setText(userProfile.trustedContactName);
            etPhone.setText(userProfile.trustedContactPhone);
            etEmail.setText(userProfile.trustedContactEmail);
        }

        builder.setView(dialogView);
        builder.setPositiveButton("Save contact", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                String name = etName.getText().toString().trim();
                String phone = etPhone.getText().toString().trim();
                String email = etEmail.getText().toString().trim();

                if (phone.isEmpty()) {
                    Toast.makeText(HumanSupportActivity.this, "Please provide a phone number", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (name.isEmpty()) {
                    name = "Trusted contact";
                }

                dbHelper.updateEmergencyContact(userId, name, phone, email);
                dbHelper.setVerification(userId, AntaraDatabaseHelper.COL_USER_CONTACT_VERIFIED, true);
                CloudSyncManager.syncUserNowAsync(HumanSupportActivity.this, userId, null);
                Toast.makeText(HumanSupportActivity.this, "Trusted contact saved locally.", Toast.LENGTH_SHORT).show();
                loadTrustedContact();
                EmergencyContactHelper.notifyEmergencyContact(
                        HumanSupportActivity.this,
                        sessionManager.getUserName(),
                        name,
                        phone,
                        email
                );
            }
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void dialPhone(String number) {
        try {
            Intent intent = new Intent(Intent.ACTION_DIAL);
            intent.setData(Uri.parse("tel:" + number.trim()));
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Could not open dialer for " + number, Toast.LENGTH_SHORT).show();
        }
    }
}
