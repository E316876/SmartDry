package com.example.SmartDry.fragments;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.SmartDry.R;
import com.example.SmartDry.mqtt.MqttTopics;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import org.eclipse.paho.client.mqttv3.IMqttActionListener;
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.IMqttToken;
import org.eclipse.paho.client.mqttv3.MqttAsyncClient;
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;

public class ControlFragment extends Fragment {

    private static final String TAG = "SmartDry";

    // ===== MQTT =====
    private static final String BROKER =
            "tcp://broker.emqx.io:1883";

    private static final String TOPIC_COMMAND =
            "smartclothesline/motor";

    private static final String TOPIC_STATE =
            "smartclothesline/motor/state";
    private static final String TOPIC_SENSORS =
            "smartclothesline/sensors/environment";

    private static final String TOPIC_HEIGHT =
            "smartclothesline/sensors/height";

    private long ultimoEstadoAltura = 0;

    private long ultimoEstadoSensores = 0;

    // ===== Vistas =====
    private TextView textAltura;
    private TextView textTemperatura;
    private TextView textHumedad;
    private TextView textLluvia;
    private TextView textEstadoDatos;
    private TextView textEstado;

    private View botonPower;

    // ===== Firebase =====
    private ListenerRegistration listenerSensores;

    // ===== MQTT y estado =====
    private MqttAsyncClient mqtt;

    private final Handler handler =
            new Handler(Looper.getMainLooper());

    private volatile boolean paginaActiva = false;

    // Estado confirmado por el M5.
    private boolean encendido = false;

    private boolean esperandoConfirmacion = false;

    private long ultimoEstadoMotor = 0;
    private long momentoComando = 0;

    // Comprobar si el motor sigue enviando datos.
    private final Runnable vigilarMotor = new Runnable() {
        @Override
        public void run() {
            if (!paginaActiva || botonPower == null) return;

            long ahora = SystemClock.elapsedRealtime();

            boolean motorDisponible =
                    mqtt != null
                            && mqtt.isConnected()
                            && ultimoEstadoMotor != 0
                            && ahora - ultimoEstadoMotor < 5000;

            if (esperandoConfirmacion &&
                    ahora - momentoComando > 4000) {

                esperandoConfirmacion = false;
                textEstado.setText("Sin confirmación del motor");
            }

            botonPower.setEnabled(
                    motorDisponible && !esperandoConfirmacion
            );

            if (!motorDisponible) {
                textEstado.setText("Motor no conectado");
            }

            // 如果超过 10 秒没有新数据，不再显示旧测量值。
            if (ultimoEstadoSensores == 0
                    || ahora - ultimoEstadoSensores > 10000) {

                mostrarTemperatura(Double.NaN);
                mostrarHumedad(Double.NaN);

                textLluvia.setText("Sensor sin conexión");

                textLluvia.setTextColor(
                        android.graphics.Color.parseColor("#64748B")
                );

                textEstadoDatos.setText(
                        "MQTT: esperando datos de sensores"
                );
            }

            if (ultimoEstadoAltura == 0
                    || ahora - ultimoEstadoAltura > 5000) {

                textAltura.setText("-- m");
            }
            handler.postDelayed(this, 1000);
        }
    };

    // ================= CREAR VISTA =================
    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {

        View view = inflater.inflate(
                R.layout.fragment_control,
                container,
                false
        );

        textAltura = view.findViewById(R.id.textAltura);
        textTemperatura =
                view.findViewById(R.id.textTemperatura);
        textHumedad = view.findViewById(R.id.textHumedad);
        textLluvia = view.findViewById(R.id.textLluvia);
        textEstadoDatos =
                view.findViewById(R.id.textEstadoDatos);
        textEstado = view.findViewById(R.id.textEstado);

        botonPower = view.findViewById(R.id.botonPower);

        textEstado.setText("Conectando motor...");

        botonPower.setClickable(true);
        botonPower.setFocusable(true);
        botonPower.setEnabled(false);

        botonPower.setOnClickListener(v -> {
            enviarComandoMotor(encendido ? "OFF" : "ON");
        });

        return view;
    }

    // ================= INICIAR =================
    @Override
    public void onStart() {
        super.onStart();

        paginaActiva = true;
        ultimoEstadoMotor = 0;
        esperandoConfirmacion = false;

        botonPower.setEnabled(false);
        textEstado.setText("Conectando motor...");

        ultimoEstadoSensores = 0;

        mostrarTemperatura(Double.NaN);
        mostrarHumedad(Double.NaN);

        textLluvia.setText("Esperando sensor...");
        textEstadoDatos.setText("Esperando datos MQTT...");
        conectarMQTT();

        handler.post(vigilarMotor);
        ultimoEstadoAltura = 0;
        textAltura.setText("-- m");
    }

    // ================= FIREBASE =================
    private void escucharFirebase() {
        if (listenerSensores != null) return;

        listenerSensores = FirebaseFirestore.getInstance()
                .collection("sensor_data")
                .document("actual")
                .addSnapshotListener((doc, error) -> {

                    if (!paginaActiva ||
                            textTemperatura == null) return;

                    if (error != null) {
                        Log.e(
                                TAG,
                                "Error al leer sensores",
                                error
                        );

                        textEstadoDatos.setText(
                                "Error al leer Firebase"
                        );

                        textTemperatura.setText("-- °C");
                        textHumedad.setText("-- %");
                        return;
                    }

                    if (doc == null || !doc.exists()) {
                        textEstadoDatos.setText(
                                "Sin datos en Firebase"
                        );

                        textTemperatura.setText("-- °C");
                        textHumedad.setText("-- %");
                        return;
                    }

                    mostrarTemperatura(
                            numero(doc.get("temperatura"))
                    );

                    mostrarHumedad(
                            numero(doc.get("humedad_aire"))
                    );

                    textEstadoDatos.setText(
                            doc.getMetadata().isFromCache()
                                    ? "Firebase: datos en caché"
                                    : "Firebase: datos recibidos"
                    );
                });
    }

    private static double numero(Object valor) {
        return valor instanceof Number
                ? ((Number) valor).doubleValue()
                : Double.NaN;
    }

    private void mostrarTemperatura(double valor) {
        textTemperatura.setText(
                Double.isFinite(valor)
                        ? String.format(
                        Locale.getDefault(),
                        "%.1f °C",
                        valor
                )
                        : "-- °C"
        );
    }

    private void mostrarHumedad(double valor) {
        textHumedad.setText(
                Double.isFinite(valor)
                        && valor >= 0
                        && valor <= 100
                        ? String.format(
                        Locale.getDefault(),
                        "%.1f %%",
                        valor
                )
                        : "-- %"
        );
    }

    // ================= CONECTAR MQTT =================
    private void conectarMQTT() {
        if (!paginaActiva || mqtt != null) return;

        try {
            final MqttAsyncClient cliente =
                    new MqttAsyncClient(
                            BROKER,
                            "SmartDryApp-" + UUID.randomUUID(),
                            new MemoryPersistence()
                    );

            mqtt = cliente;

            cliente.setCallback(new MqttCallbackExtended() {
                @Override
                public void connectComplete(
                        boolean reconnect,
                        String serverURI) {

                    handler.post(() -> {
                        if (!esClienteActual(cliente)) return;

                        textEstado.setText(
                                "Esperando datos del motor..."
                        );

                        suscribirMotor(cliente);
                    });
                }

                @Override
                public void connectionLost(Throwable cause) {
                    handler.post(() -> {
                        if (!esClienteActual(cliente)) return;

                        ultimoEstadoMotor = 0;
                        esperandoConfirmacion = false;

                        botonPower.setEnabled(false);
                        textEstado.setText("MQTT desconectado");
                    });
                }

                @Override
                public void messageArrived(
                        String topic,
                        MqttMessage message) {

                    if (!TOPIC_STATE.equals(topic)
                            && !TOPIC_SENSORS.equals(topic)
                            && !TOPIC_HEIGHT.equals(topic)) {
                        return;
                    }

                    if (message.isRetained()) return;

                    String payload = new String(
                            message.getPayload(),
                            StandardCharsets.UTF_8
                    );

                    handler.post(() -> {
                        if (!esClienteActual(cliente)) return;

                        if (TOPIC_STATE.equals(topic)) {
                            actualizarMotor(payload);

                        } else if (TOPIC_SENSORS.equals(topic)) {
                            actualizarSensores(payload);

                        } else if (TOPIC_HEIGHT.equals(topic)) {
                            actualizarAltura(payload);
                        }
                    });
                }

                @Override
                public void deliveryComplete(
                        IMqttDeliveryToken token) {
                }
            });

            MqttConnectOptions opciones =
                    new MqttConnectOptions();

            opciones.setAutomaticReconnect(true);
            opciones.setCleanSession(true);
            opciones.setConnectionTimeout(10);
            opciones.setKeepAliveInterval(20);

            cliente.connect(
                    opciones,
                    null,
                    new IMqttActionListener() {
                        @Override
                        public void onSuccess(
                                IMqttToken asyncActionToken) {
                            // connectComplete suscribe el estado.
                        }

                        @Override
                        public void onFailure(
                                IMqttToken asyncActionToken,
                                Throwable exception) {

                            Log.e(
                                    TAG,
                                    "Error al conectar MQTT",
                                    exception
                            );

                            handler.post(() -> {
                                if (!esClienteActual(cliente)) {
                                    return;
                                }

                                mqtt = null;
                                cerrarCliente(cliente);

                                textEstado.setText(
                                        "Reintentando MQTT..."
                                );

                                handler.postDelayed(() -> {
                                    if (paginaActiva &&
                                            mqtt == null) {
                                        conectarMQTT();
                                    }
                                }, 5000);
                            });
                        }
                    }
            );

        } catch (MqttException e) {
            Log.e(TAG, "Error al crear MQTT", e);

            MqttAsyncClient anterior = mqtt;
            mqtt = null;

            if (anterior != null) {
                cerrarCliente(anterior);
            }

            if (textEstado != null) {
                textEstado.setText("Error de configuración MQTT");
            }
        }
    }

    private boolean esClienteActual(MqttAsyncClient cliente) {
        return paginaActiva
                && mqtt == cliente
                && botonPower != null;
    }

    // ================= SUSCRIBIR ESTADO =================
    private void suscribirMotor(MqttAsyncClient cliente) {
        try {
            cliente.subscribe(
                    new String[]{
                            TOPIC_STATE,
                            TOPIC_SENSORS,
                            TOPIC_HEIGHT
                    },
                    new int[]{1, 1, 1},
                    null,
                    new IMqttActionListener() {
                        @Override
                        public void onSuccess(
                                IMqttToken asyncActionToken) {

                            handler.post(() -> {
                                if (!esClienteActual(cliente)) {
                                    return;
                                }

                                // Solicitar estado actual.
                                publicarMensaje("GET");
                            });
                        }

                        @Override
                        public void onFailure(
                                IMqttToken asyncActionToken,
                                Throwable exception) {

                            Log.e(
                                    TAG,
                                    "Error al suscribirse",
                                    exception
                            );

                            handler.postDelayed(() -> {
                                if (esClienteActual(cliente)
                                        && cliente.isConnected()) {
                                    suscribirMotor(cliente);
                                }
                            }, 3000);
                        }
                    }
            );

        } catch (MqttException e) {
            Log.e(TAG, "Error al suscribir motor", e);
        }
    }

    // ================= ENVIAR ON / OFF =================
    private void enviarComandoMotor(String comando) {
        if (mqtt == null || !mqtt.isConnected()
                || ultimoEstadoMotor == 0
                || SystemClock.elapsedRealtime()
                - ultimoEstadoMotor >= 5000) {

            Toast.makeText(
                    requireContext(),
                    "Motor no conectado",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        if (publicarMensaje(comando)) {
            esperandoConfirmacion = true;
            momentoComando = SystemClock.elapsedRealtime();

            botonPower.setEnabled(false);

            textEstado.setText(
                    "ON".equals(comando)
                            ? "Enviando: extender..."
                            : "Enviando: recoger..."
            );
        }
    }

    private boolean publicarMensaje(String comando) {
        if (mqtt == null || !mqtt.isConnected()) return false;

        try {
            MqttMessage mensaje = new MqttMessage(
                    comando.getBytes(StandardCharsets.UTF_8)
            );

            mensaje.setQos(1);

            // No ejecutar comandos antiguos al reconectar.
            mensaje.setRetained(false);

            mqtt.publish(TOPIC_COMMAND, mensaje);

            return true;

        } catch (MqttException e) {
            Log.e(TAG, "Error al enviar " + comando, e);

            if (getContext() != null) {
                Toast.makeText(
                        getContext(),
                        "No se pudo enviar el comando",
                        Toast.LENGTH_SHORT
                ).show();
            }

            return false;
        }
    }

    // ================= ESTADO DEL MOTOR =================
    private void actualizarMotor(String payload) {
        try {
            JSONObject datos = new JSONObject(payload);

            boolean nuevoEncendido = datos.getBoolean("on");
            boolean moviendo = datos.getBoolean("moving");
            long posicion = datos.getLong("position");
            long destino = datos.getLong("target");

            encendido = nuevoEncendido;
            ultimoEstadoMotor = SystemClock.elapsedRealtime();

            esperandoConfirmacion = false;
            botonPower.setEnabled(true);

            // Si el botón es un TextView/Button, actualizar texto.
            // Si es un contenedor, conservar su diseño original.
            if (botonPower instanceof TextView) {
                ((TextView) botonPower).setText(
                        encendido ? "⏻\nON" : "⏻\nOFF"
                );
            }

            botonPower.setContentDescription(
                    encendido
                            ? "Recoger tendedero"
                            : "Extender tendedero"
            );

            if (moviendo) {
                textEstado.setText(
                        encendido
                                ? "Extendiendo..."
                                : "Recogiendo..."
                );

            } else if (posicion == 0) {
                textEstado.setText("Recogido · OFF");

            } else if (encendido && posicion == destino) {
                textEstado.setText("Extendido · ON");

            } else {
                textEstado.setText("Motor detenido");
            }

            Log.d(
                    TAG,
                    "Motor: posición=" + posicion
                            + ", destino=" + destino
                            + ", moviendo=" + moviendo
            );

        } catch (Exception e) {
            Log.e(TAG, "Estado del motor incorrecto", e);
        }
    }

    private void actualizarSensores(String payload) {
        try {
            JSONObject datos = new JSONObject(payload);

            double temperatura =
                    datos.optDouble("temperature", Double.NaN);

            double humedadAire =
                    datos.optDouble("humidity", Double.NaN);

            double humedadSonda =
                    datos.optDouble("wetness", Double.NaN);

            boolean calibrado =
                    datos.getBoolean("calibrated");

            mostrarTemperatura(temperatura);
            mostrarHumedad(humedadAire);

            ultimoEstadoSensores =
                    SystemClock.elapsedRealtime();

            textEstadoDatos.setText(
                    "MQTT: datos de sensores recibidos"
            );

            if (!calibrado
                    || !Double.isFinite(humedadSonda)
                    || datos.isNull("rain")) {

                textLluvia.setText(
                        "Humedad: -- %\n"
                                + "Calibrar: A seco / B mojado"
                );

                textLluvia.setTextColor(
                        android.graphics.Color.parseColor("#64748B")
                );

                return;
            }

            boolean lluvia = datos.getBoolean("rain");

            String estadoLluvia = lluvia
                    ? "Posible lluvia: agua detectada"
                    : "Sin agua detectada";

            textLluvia.setText(
                    String.format(
                            Locale.getDefault(),
                            "Humedad: %.1f %%\n%s",
                            humedadSonda,
                            estadoLluvia
                    )
            );

            textLluvia.setTextColor(
                    android.graphics.Color.parseColor(
                            lluvia ? "#FF0000" : "#16834A"
                    )
            );

        } catch (Exception e) {
            Log.e(
                    TAG,
                    "Datos de sensores incorrectos",
                    e
            );
        }
    }

    private void actualizarAltura(String payload) {
        try {
            JSONObject datos = new JSONObject(payload);

            boolean valido = datos.getBoolean("valid");

            double alturaCm =
                    datos.optDouble("height_cm", Double.NaN);

            ultimoEstadoAltura =
                    SystemClock.elapsedRealtime();

            if (!valido
                    || !Double.isFinite(alturaCm)
                    || alturaCm < 0) {

                textAltura.setText("-- m");
                return;
            }

            textAltura.setText(
                    String.format(
                            Locale.getDefault(),
                            "%.2f m",
                            alturaCm / 100.0
                    )
            );

        } catch (Exception e) {
            textAltura.setText("-- m");
            Log.e(TAG, "Datos de altura incorrectos", e);
        }
    }

    // ================= OTROS DATOS MQTT =================
    // Se conserva el método de tu código original.
    // Requiere que otro cliente le entregue estos datos.
    public void recibirDatoMqtt(String topic, String payload) {
        if (topic == null || payload == null) return;

        handler.post(() -> {
            if (!paginaActiva || textAltura == null) return;

            if (TOPIC_STATE.equals(topic)) {
                actualizarMotor(payload);
                return;
            }

            String dato = payload.trim();
            double valor;

            try {
                valor = Double.parseDouble(dato);
            } catch (NumberFormatException e) {
                valor = Double.NaN;
            }

            switch (topic) {
                case MqttTopics.TEMPERATURE:
                    mostrarTemperatura(valor);
                    break;

                case MqttTopics.HUMIDITY:
                    mostrarHumedad(valor);
                    break;

                case MqttTopics.DISTANCE:
                    textAltura.setText(
                            Double.isFinite(valor) && valor >= 0
                                    ? String.format(
                                    Locale.getDefault(),
                                    "%.2f m",
                                    valor / 100.0
                            )
                                    : "-- m"
                    );
                    break;

                case MqttTopics.RAIN:
                    textLluvia.setText(
                            "1".equals(dato)
                                    ? "Lluvia detectada"
                                    : "0".equals(dato)
                                      ? "Sin lluvia"
                                      : "Sin datos"
                    );

                    textLluvia.setTextColor(
                            android.graphics.Color.parseColor(
                                    "1".equals(dato)
                                            ? "#0088EF"
                                            : "0".equals(dato)
                                              ? "#16834A"
                                              : "#64748B"
                            )
                    );
                    break;

                case MqttTopics.DEVICE_STATUS:
                    // Este campo muestra ahora el estado del motor.
                    // No sobrescribirlo con otro dispositivo.
                    Log.d(TAG, "Estado de otro ESP32: " + dato);
                    break;

                default:
                    break;
            }
        });
    }

    // ================= CERRAR MQTT =================
    private void cerrarCliente(MqttAsyncClient cliente) {
        new Thread(() -> {
            try {
                cliente.disconnectForcibly(0, 500);
            } catch (MqttException e) {
                Log.d(TAG, "Cliente MQTT desconectado");
            } finally {
                try {
                    cliente.close(true);
                } catch (MqttException e) {
                    Log.e(TAG, "Error al cerrar MQTT", e);
                }
            }
        }).start();
    }

    // ================= DETENER PAGINA =================
    @Override
    public void onStop() {
        paginaActiva = false;

        handler.removeCallbacksAndMessages(null);

        if (listenerSensores != null) {
            listenerSensores.remove();
            listenerSensores = null;
        }

        MqttAsyncClient anterior = mqtt;
        mqtt = null;

        if (anterior != null) {
            cerrarCliente(anterior);
        }

        ultimoEstadoMotor = 0;
        esperandoConfirmacion = false;

        super.onStop();
    }

    @Override
    public void onDestroyView() {
        textAltura = null;
        textTemperatura = null;
        textHumedad = null;
        textLluvia = null;
        textEstadoDatos = null;
        textEstado = null;
        botonPower = null;

        super.onDestroyView();
    }
}