package com.example.SmartDry;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

public class LoginActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        Button google = findViewById(R.id.btnGoogle);
        Button x = findViewById(R.id.btnX);

        google.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mostrarPendiente();
            }
        });

        x.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mostrarPendiente();
            }
        });
    }

    private void mostrarPendiente() {
        Toast.makeText(
                this,
                R.string.login_pending,
                Toast.LENGTH_SHORT
        ).show();
    }
}
