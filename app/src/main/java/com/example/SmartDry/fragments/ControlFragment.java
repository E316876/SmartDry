
package com.example.SmartDry.fragments;

import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.SmartDry.R;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.Locale;

public class ControlFragment extends Fragment {

    private TextView textEstado;
    private TextView textAltura;
    private TextView textTemperatura;
    private TextView textHumedad;
    private Button botonPower;

    // Firebase Firestore
    private FirebaseFirestore db;
    private ListenerRegistration listenerSensores;

    // Estado simulado del botón
    private boolean encendido = false;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {

        View view = inflater.inflate(
                R.layout.fragment_control, container, false);

        // Obtener elementos del XML
        textEstado = view.findViewById(R.id.textEstado);
        textAltura = view.findViewById(R.id.textAltura);
        textTemperatura = view.findViewById(R.id.textTemperatura);
        textHumedad = view.findViewById(R.id.textHumedad);
        botonPower = view.findViewById(R.id.botonPower);

        // Inicializar Firestore
        db = FirebaseFirestore.getInstance();

        // Esperar datos reales
        textTemperatura.setText("-- °C");
        textHumedad.setText("-- %");

        // Estos datos siguen siendo simulados
        textEstado.setText("● En reposo");
        textAltura.setText("Altura: 1.2 m");

        // Botón ON/OFF: todavía no controla el ESP32
        botonPower.setOnClickListener(v -> {

            encendido = !encendido;

            if (encendido) {
                textEstado.setText("● En funcionamiento");
                botonPower.setText("⏻\n\nON");
            } else {
                textEstado.setText("● En reposo");
                botonPower.setText("⏻\n\nOFF");
            }
        });

        return view;
    }

    // Escuchar datos reales de Firebase
    private void escucharSensores() {

        if (listenerSensores != null) {
            return;
        }

        listenerSensores = db.collection("sensor_data")
                .document("actual")
                .addSnapshotListener((documento, error) -> {

                    if (error != null) {
                        Log.e("SmartDry",
                                "Error al leer sensores", error);
                        return;
                    }

                    if (documento == null || !documento.exists()) {
                        Log.d("SmartDry",
                                "No existe sensor_data/actual");
                        return;
                    }

                    if (getView() == null) {
                        return;
                    }

                    // Leer temperatura y humedad
                    Double temperatura =
                            documento.getDouble("temperatura");

                    Double humedad =
                            documento.getDouble("humedad_aire");

                    // Mostrar temperatura
                    if (temperatura != null) {
                        textTemperatura.setText(
                                String.format(
                                        Locale.getDefault(),
                                        "%.1f °C",
                                        temperatura));
                    } else {
                        textTemperatura.setText("-- °C");
                    }

                    // Mostrar humedad
                    if (humedad != null) {
                        textHumedad.setText(
                                String.format(
                                        Locale.getDefault(),
                                        "%.1f %%",
                                        humedad));
                    } else {
                        textHumedad.setText("-- %");
                    }

                    Log.d("SmartDry",
                            "Datos recibidos: " + documento.getData());
                });
    }

    @Override
    public void onStart() {
        super.onStart();

        // Escuchar cuando la página está activa
        escucharSensores();
    }

    @Override
    public void onStop() {

        // Detener escucha al salir de la página
        if (listenerSensores != null) {
            listenerSensores.remove();
            listenerSensores = null;
        }

        super.onStop();
    }

    @Override
    public void onDestroyView() {
        textEstado = null;
        textAltura = null;
        textTemperatura = null;
        textHumedad = null;
        botonPower = null;

        super.onDestroyView();
    }
}
