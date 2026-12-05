package com.antara.app;

import android.content.Intent;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.res.ResourcesCompat;

import com.antara.app.data.AntaraDatabaseHelper;
import com.antara.app.data.SessionManager;
import com.antara.app.utils.PersonaHelper;
import com.antara.app.utils.ThemeHelper;

import java.util.ArrayList;
import java.util.List;

public class PersonaSelectionActivity extends AppCompatActivity {

    public static final String EXTRA_IS_ONBOARDING = "is_onboarding";

    private static class CardRefs {
        final String key;
        final LinearLayout card;
        final View radio;
        final TextView badge;

        CardRefs(String key, LinearLayout card, View radio, TextView badge) {
            this.key = key;
            this.card = card;
            this.radio = radio;
            this.badge = badge;
        }
    }

    private boolean isOnboarding;
    private String selectedPersonaKey = PersonaHelper.KEY_MAYA;
    private Button btnConfirm;
    private final List<CardRefs> cardRefsList = new ArrayList<>();

    private AntaraDatabaseHelper dbHelper;
    private SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeHelper.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_persona_selection);

        dbHelper = new AntaraDatabaseHelper(this);
        sessionManager = new SessionManager(this);

        isOnboarding = getIntent().getBooleanExtra(EXTRA_IS_ONBOARDING, false);

        ImageButton btnBack = findViewById(R.id.btn_persona_back);
        if (btnBack != null) {
            btnBack.setVisibility(isOnboarding ? View.GONE : View.VISIBLE);
            btnBack.setOnClickListener(v -> finish());
        }

        btnConfirm = findViewById(R.id.btn_persona_confirm);
        TextView tvTitle = findViewById(R.id.tv_persona_title);

        AntaraDatabaseHelper.UserProfile profile = dbHelper.getUserProfile(sessionManager.getUserId());
        if (profile != null && PersonaHelper.isValidKey(profile.companionPersona)) {
            selectedPersonaKey = profile.companionPersona;
        } else if (PersonaHelper.isValidKey(sessionManager.getCompanionPersona())) {
            selectedPersonaKey = sessionManager.getCompanionPersona();
        }

        if (!isOnboarding && tvTitle != null) {
            tvTitle.setText("Change your companion");
        }

        LinearLayout container = findViewById(R.id.container_persona_cards);
        buildPersonaCards(container);
        updateSelectionUi();

        btnConfirm.setOnClickListener(v -> saveAndProceed());
    }

    private void buildPersonaCards(LinearLayout container) {
        container.removeAllViews();
        cardRefsList.clear();

        List<PersonaHelper.Persona> personas = PersonaHelper.getAll();
        for (int i = 0; i < personas.size(); i++) {
            final PersonaHelper.Persona persona = personas.get(i);

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            int pad = dpToPx(18);
            card.setPadding(pad, pad, pad, pad);
            card.setClickable(true);
            card.setFocusable(true);
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            cardLp.topMargin = dpToPx(i == 0 ? 4 : 12);
            card.setLayoutParams(cardLp);

            LinearLayout headerRow = new LinearLayout(this);
            headerRow.setOrientation(LinearLayout.HORIZONTAL);
            headerRow.setGravity(Gravity.CENTER_VERTICAL);

            View radio = new View(this);
            LinearLayout.LayoutParams radioLp = new LinearLayout.LayoutParams(dpToPx(22), dpToPx(22));
            radio.setLayoutParams(radioLp);
            headerRow.addView(radio);

            LinearLayout titleCol = new LinearLayout(this);
            titleCol.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams titleColLp = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            titleColLp.setMarginStart(dpToPx(12));
            titleCol.setLayoutParams(titleColLp);

            TextView tvName = new TextView(this);
            tvName.setText(persona.name);
            tvName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
            tvName.setTypeface(ResourcesCompat.getFont(this, R.font.nunito_bold));
            tvName.setTextColor(resolveAttrColor(R.attr.antaraTextPrimary));
            titleCol.addView(tvName);

            TextView tvRole = new TextView(this);
            tvRole.setText(persona.roleTitle);
            tvRole.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            tvRole.setTypeface(ResourcesCompat.getFont(this, R.font.nunito_semibold));
            tvRole.setTextColor(resolveAttrColor(R.attr.antaraPrimary));
            titleCol.addView(tvRole);

            headerRow.addView(titleCol);

            TextView tvBadge = new TextView(this);
            tvBadge.setText("Selected");
            tvBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            tvBadge.setTypeface(ResourcesCompat.getFont(this, R.font.nunito_bold));
            tvBadge.setTextColor(resolveAttrColor(R.attr.antaraPrimary));
            headerRow.addView(tvBadge);

            card.addView(headerRow);

            TextView tvDesc = new TextView(this);
            tvDesc.setText(persona.description);
            tvDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            tvDesc.setTypeface(ResourcesCompat.getFont(this, R.font.nunito_regular));
            tvDesc.setTextColor(resolveAttrColor(R.attr.antaraTextSecondary));
            LinearLayout.LayoutParams descLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            descLp.topMargin = dpToPx(8);
            tvDesc.setLayoutParams(descLp);
            card.addView(tvDesc);

            card.setOnClickListener(v -> {
                selectedPersonaKey = persona.key;
                updateSelectionUi();
            });

            container.addView(card);
            cardRefsList.add(new CardRefs(persona.key, card, radio, tvBadge));
        }
    }

    private void updateSelectionUi() {
        for (CardRefs refs : cardRefsList) {
            boolean selected = refs.key.equals(selectedPersonaKey);
            refs.card.setBackgroundResource(selected ? R.drawable.bg_panel_sage : R.drawable.bg_card);
            refs.radio.setBackgroundResource(selected
                    ? R.drawable.bg_theme_radio_selected
                    : R.drawable.bg_theme_radio_unselected);
            refs.badge.setVisibility(selected ? View.VISIBLE : View.GONE);
        }
        PersonaHelper.Persona current = PersonaHelper.getOrDefault(selectedPersonaKey);
        if (btnConfirm != null) {
            btnConfirm.setText(isOnboarding
                    ? ("Continue with " + current.name)
                    : ("Save " + current.name));
        }
    }

    private void saveAndProceed() {
        long userId = sessionManager.getUserId();
        if (userId > 0) {
            dbHelper.updateCompanionPersona(userId, selectedPersonaKey);
        }
        sessionManager.setCompanionPersona(selectedPersonaKey);

        PersonaHelper.Persona chosen = PersonaHelper.getOrDefault(selectedPersonaKey);
        Toast.makeText(this,
                isOnboarding
                        ? ("You're paired with " + chosen.name + ". You can change anytime in Settings.")
                        : ("Companion updated to " + chosen.name + "."),
                Toast.LENGTH_SHORT).show();

        if (isOnboarding) {
            Intent intent = new Intent(PersonaSelectionActivity.this, MainActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            overridePendingTransition(R.anim.fade_in_soft, R.anim.fade_out_soft);
        } else {
            setResult(RESULT_OK);
        }
        finish();
    }

    private int resolveAttrColor(int attr) {
        TypedValue tv = new TypedValue();
        getTheme().resolveAttribute(attr, tv, true);
        return tv.data;
    }

    private int dpToPx(int dp) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics());
    }
}
