
package com.example.SmartDry.activities;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.Toast;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.example.SmartDry.R;
import com.facebook.login.LoginBehavior;
import com.facebook.login.LoginManager;
import com.firebase.ui.auth.AuthUI;
import com.firebase.ui.auth.IdpResponse;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.Arrays;
import java.util.List;

public class LoginActivity extends AppCompatActivity {

    private static final String TAG = "SmartDryLogin";

    // Recibir el resultado de FirebaseUI
    private final ActivityResultLauncher<Intent> loginLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(),
                    new ActivityResultCallback<ActivityResult>() {

                        @Override
                        public void onActivityResult(ActivityResult result) {

                            // MODIFICADO: Un resultado correcto no es un error.
                            Log.d(TAG, "Resultado de FirebaseUI: " + result.getResultCode());

                            IdpResponse response =
                                    IdpResponse.fromResultIntent(
                                            result.getData());

                            FirebaseUser user =
                                    FirebaseAuth.getInstance()
                                            .getCurrentUser();

                            if (result.getResultCode() == RESULT_OK
                                    && user != null) {

                                // Inicio de sesion correcto
                                Log.d(TAG, "Login correcto");

                                Toast.makeText(
                                        LoginActivity.this,
                                        "Inicio de sesion correcto",
                                        Toast.LENGTH_SHORT
                                ).show();

                                Intent intent = new Intent(
                                        LoginActivity.this,
                                        MainActivity.class
                                );

                                startActivity(intent);
                                finish();

                            } else {

                                // Inicio de sesion cancelado o fallido
                                if (response == null) {

                                    Log.e(TAG,
                                            "Login cancelado. Response null");

                                    Toast.makeText(
                                            LoginActivity.this,
                                            "Inicio de sesion cancelado",
                                            Toast.LENGTH_LONG
                                    ).show();

                                } else if (response.getError() != null) {

                                    Log.e(TAG,
                                            "Error de autenticacion",
                                            response.getError());

                                    String mensaje =
                                            response.getError().getMessage();

                                    Toast.makeText(
                                            LoginActivity.this,
                                            "Error: " + mensaje,
                                            Toast.LENGTH_LONG
                                    ).show();

                                } else {

                                    Log.e(TAG,
                                            "Login no completado");

                                    Toast.makeText(
                                            LoginActivity.this,
                                            "No se pudo iniciar sesion",
                                            Toast.LENGTH_LONG
                                    ).show();
                                }
                            }
                        }
                    }
            );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_login);

        Button login = findViewById(R.id.btnGoogle);
        // MODIFICADO: FirebaseUI 9.1.1 usa GoogleSignIn para el botón de Google.
        login.setOnClickListener(v -> {
            login.setEnabled(false);
            // NUEVO: Olvida la cuenta anterior sin revocar permisos ni cerrar Firebase.
            GoogleSignIn.getClient(this, GoogleSignInOptions.DEFAULT_SIGN_IN)
                    .signOut()
                    .addOnCompleteListener(this, tarea -> {
                        login.setEnabled(true);
                        if (!tarea.isSuccessful()) {
                            Log.w(TAG, "No se pudo borrar la selección de Google", tarea.getException());
                        }
                        iniciarSesion();
                    });
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        // NUEVO: Recupera el botón si se interrumpió la preparación al salir de la app.
        findViewById(R.id.btnGoogle).setEnabled(true);
    }

    private void iniciarSesion() {

        // NUEVO: Usar la autorización web sin abrir la aplicación de Facebook.
        LoginManager.getInstance().setLoginBehavior(LoginBehavior.WEB_ONLY);

        Log.d(TAG, "Iniciando FirebaseUI");

        List<AuthUI.IdpConfig> providers = Arrays.asList(
                new AuthUI.IdpConfig.EmailBuilder().build(),
                new AuthUI.IdpConfig.GoogleBuilder().build(),
                new AuthUI.IdpConfig.FacebookBuilder().build()
        );

        Intent intent = AuthUI.getInstance()
                .createSignInIntentBuilder()
                .setAvailableProviders(providers)
                // MODIFICADO: Muestra los proveedores sin recuperar ni guardar credenciales automáticamente.
                .setCredentialManagerEnabled(false)
                .build();

        loginLauncher.launch(intent);
    }
}
