package com.example.SmartDry.fragments;

import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.example.SmartDry.R;
import com.example.SmartDry.mqtt.MqttTopics;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.Locale;

public class ControlFragment extends Fragment {
    private TextView textAltura, textTemperatura, textHumedad, textLluvia;
    private TextView textEstadoDatos, textEstado;
    private ListenerRegistration listenerSensores;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
            @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_control, container, false);
        textAltura = view.findViewById(R.id.textAltura);
        textTemperatura = view.findViewById(R.id.textTemperatura);
        textHumedad = view.findViewById(R.id.textHumedad);
        textLluvia = view.findViewById(R.id.textLluvia);
        textEstadoDatos = view.findViewById(R.id.textEstadoDatos);
        textEstado = view.findViewById(R.id.textEstado);
        // El control del motor queda pendiente de la integracion con ESP32.
        view.findViewById(R.id.botonPower).setClickable(false);
        view.findViewById(R.id.botonPower).setFocusable(false);
        return view;
    }

    @Override
    public void onStart() {
        super.onStart();
        if (listenerSensores != null) return;
        listenerSensores = FirebaseFirestore.getInstance()
                .collection("sensor_data").document("actual")
                .addSnapshotListener((doc, error) -> {
                    if (textTemperatura == null) return;
                    if (error != null) {
                        Log.e("SmartDry", "Error al leer sensores", error);
                        textEstadoDatos.setText("Error al leer Firebase");
                        textTemperatura.setText("-- \u00b0C");
                        textHumedad.setText("-- %");
                        return;
                    }
                    if (doc == null || !doc.exists()) {
                        textEstadoDatos.setText("Sin datos en Firebase");
                        textTemperatura.setText("-- \u00b0C");
                        textHumedad.setText("-- %");
                        return;
                    }
                    mostrarTemperatura(numero(doc.get("temperatura")));
                    mostrarHumedad(numero(doc.get("humedad_aire")));
                    textEstadoDatos.setText(doc.getMetadata().isFromCache()
                            ? "Firebase: datos en cach\u00e9" : "Firebase: datos recibidos");
                });
    }

    private static double numero(Object valor) {
        return valor instanceof Number ? ((Number) valor).doubleValue() : Double.NaN;
    }

    private void mostrarTemperatura(double valor) {
        textTemperatura.setText(Double.isFinite(valor)
                ? String.format(Locale.getDefault(), "%.1f \u00b0C", valor) : "-- \u00b0C");
    }

    private void mostrarHumedad(double valor) {
        textHumedad.setText(Double.isFinite(valor) && valor >= 0 && valor <= 100
                ? String.format(Locale.getDefault(), "%.1f %%", valor) : "-- %");
    }

    // Punto de entrada para el futuro cliente MQTT. Todavia no hay broker conectado.
    public void recibirDatoMqtt(String topic, String payload) {
        if (topic == null || payload == null || getActivity() == null) return;
        requireActivity().runOnUiThread(() -> {
            if (textAltura == null) return;
            String dato = payload.trim();
            double valor;
            try { valor = Double.parseDouble(dato); }
            catch (NumberFormatException e) { valor = Double.NaN; }
            switch (topic) {
                case MqttTopics.TEMPERATURE:
                    mostrarTemperatura(valor);
                    break;
                case MqttTopics.HUMIDITY:
                    mostrarHumedad(valor);
                    break;
                case MqttTopics.DISTANCE:
                    // Supone sensor orientado al suelo; pendiente de calibracion.
                    textAltura.setText(Double.isFinite(valor) && valor >= 0
                            ? String.format(Locale.getDefault(), "%.2f m", valor / 100.0) : "-- m");
                    break;
                case MqttTopics.RAIN:
                    textLluvia.setText("1".equals(dato) ? "Lluvia detectada"
                            : "0".equals(dato) ? "Sin lluvia" : "Sin datos");
                    textLluvia.setTextColor(android.graphics.Color.parseColor(
                            "1".equals(dato) ? "#0088EF" : "0".equals(dato) ? "#16834A" : "#64748B"));
                    break;
                case MqttTopics.DEVICE_STATUS:
                    textEstado.setText("ONLINE".equalsIgnoreCase(dato) ? "ESP32 conectado"
                            : "OFFLINE".equalsIgnoreCase(dato) ? "ESP32 no conectado" : "Estado desconocido");
                    break;
                default:
                    break;
            }
        });
    }

    @Override
    public void onStop() {
        if (listenerSensores != null) {
            listenerSensores.remove();
            listenerSensores = null;
        }
        super.onStop();
    }

    @Override
    public void onDestroyView() {
        textAltura = textTemperatura = textHumedad = textLluvia = null;
        textEstadoDatos = textEstado = null;
        super.onDestroyView();
    }
}
