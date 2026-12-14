package com.example.primeiraapp;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public class AccountPage extends AppCompatActivity {
    FirebaseAuth mAuth;
    EditText cellNumber;
    TextView displayNameText;
    TextView emailText;
    TextView availabilityText;
    Button btnSave, btnLogout;
    FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_account_page);
        com.example.primeiraapp.ui.SystemBarInsetsHelper.apply(this);

        mAuth = FirebaseAuth.getInstance();
        cellNumber = findViewById(R.id.phonenumber);
        displayNameText = findViewById(R.id.name);
        emailText = findViewById(R.id.accountEmail);
        availabilityText = findViewById(R.id.availability);
        btnLogout = findViewById(R.id.LogoutButton);
        btnSave = findViewById(R.id.btnSave);
        db = FirebaseFirestore.getInstance();

        View backBtn = findViewById(R.id.btnBackAccount);
        if (backBtn != null) {
            backBtn.setOnClickListener(v -> finish());
        }

        loadUserProfile();

        btnSave.setOnClickListener(v -> {
            String number = cellNumber.getText().toString().trim();
            if (number.isEmpty()) {
                Toast.makeText(AccountPage.this, "Por favor, insira o número", Toast.LENGTH_SHORT).show();
                return;
            }

            FirebaseUser user = mAuth.getCurrentUser();
            if (user == null) {
                Toast.makeText(AccountPage.this, "Erro: Inicia sessão primeiro!", Toast.LENGTH_SHORT).show();
                return;
            }

            Map<String, Object> userUpdates = new HashMap<>();
            userUpdates.put("phoneNumber", number);

            db.collection("Users").document(user.getUid())
                    .set(userUpdates, SetOptions.merge())
                    .addOnSuccessListener(documentReference -> {
                        Toast.makeText(AccountPage.this, "Guardado na base de dados", Toast.LENGTH_SHORT).show();
                    })
                    .addOnFailureListener(e -> {
                        Toast.makeText(AccountPage.this, "Erro ao adicionar o número: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
        });

        btnLogout.setOnClickListener(v -> {
            mAuth.signOut();
            Toast.makeText(AccountPage.this, "Sessão terminada", Toast.LENGTH_SHORT).show();
            Intent goLoginPage = new Intent(AccountPage.this, LoginActivity.class);
            startActivity(goLoginPage);
            finish();
        });
    }

    private void loadUserProfile() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) {
            return;
        }

        if (emailText != null && user.getEmail() != null && !user.getEmail().isEmpty()) {
            emailText.setText(user.getEmail());
            emailText.setVisibility(View.VISIBLE);
        }

        db.collection("Users").document(user.getUid())
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (!documentSnapshot.exists()) {
                        displayNameText.setText(user.getEmail() != null ? user.getEmail() : "Utilizador");
                        renderAvailability(null);
                        return;
                    }

                    String savedName = documentSnapshot.getString("displayName");
                    if (savedName != null && !savedName.trim().isEmpty()) {
                        displayNameText.setText(savedName);
                    } else if (user.getEmail() != null) {
                        displayNameText.setText(user.getEmail());
                    } else {
                        displayNameText.setText("Utilizador");
                    }

                    String savedPhone = documentSnapshot.getString("phoneNumber");
                    if (savedPhone != null && !savedPhone.trim().isEmpty()) {
                        cellNumber.setText(savedPhone);
                    }

                    renderAvailability(documentSnapshot.getString("availability"));
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(AccountPage.this, "Erro ao carregar dados: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void renderAvailability(String rawAvailability) {
        if (availabilityText == null) {
            return;
        }
        if (rawAvailability == null || rawAvailability.trim().isEmpty()) {
            availabilityText.setText("Por definir");
            availabilityText.setBackgroundResource(R.drawable.bg_badge_neutral);
            availabilityText.setTextColor(getResources().getColor(R.color.text_secondary));
            return;
        }

        Set<String> parsedSlots = Disponibility.parseAvailabilityString(rawAvailability);
        if (!parsedSlots.isEmpty()) {
            String label = parsedSlots.size() == 1
                    ? "1 bloco semanal"
                    : parsedSlots.size() + " blocos semanais";
            availabilityText.setText(label);
        } else {
            availabilityText.setText(rawAvailability.trim());
        }
        availabilityText.setBackgroundResource(R.drawable.bg_badge_subscribed);
        availabilityText.setTextColor(getResources().getColor(R.color.status_subscribed_text));
    }
}
