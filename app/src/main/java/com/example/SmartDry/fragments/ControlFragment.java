package com.example.SmartDry.fragments;

import android.graphics.Color;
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

import org.json.JSONObject;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketTimeoutException;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ControlFragment extends Fragment {

    private static final String TAG = "SmartDryUDP";

    // 安卓接收端口
    private static final int UDP_PORT = 8888;

    private TextView textAltura;
    private TextView textTemperatura;
    private TextView textHumedad;
    private TextView textLluvia;
    private TextView textEstadoDatos;
    private TextView textEstado;

    private View botonPower;

    private final Handler handler =
            new Handler(Looper.getMainLooper());

    private volatile DatagramSocket udpSocket;

    private ExecutorService sendExecutor;

    private volatile boolean paginaActiva = false;

    // 区分多次进入页面，避免旧线程更新新页面
    private volatile int generacion = 0;

    // 从收到的马达状态中获取
    private InetAddress motorAddress;
    private int motorPort = 0;

    private boolean encendido = false;

    private long ultimoEstadoMotor = 0;
    private long ultimoEstadoSensores = 0;
    private long ultimoEstadoAltura = 0;

    // 待确认的控制命令
    private String pendingId;
    private String pendingPayload;
    private InetAddress pendingAddress;
    private int pendingPort;

    private long ultimoEnvio = 0;
    private int intentos = 0;

    // ================= VISTA =================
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

        botonPower.setClickable(true);
        botonPower.setFocusable(true);
        botonPower.setEnabled(false);

        botonPower.setOnClickListener(v ->
                enviarComandoMotor(encendido ? "OFF" : "ON")
        );

        return view;
    }

    // ================= INICIAR =================
    @Override
    public void onStart() {
        super.onStart();

        paginaActiva = true;
        int sesion = ++generacion;

        ultimoEstadoMotor = 0;
        ultimoEstadoSensores = 0;
        ultimoEstadoAltura = 0;

        motorAddress = null;
        motorPort = 0;

        limpiarComando();

        textAltura.setText("-- m");
        mostrarTemperatura(Double.NaN);
        mostrarHumedad(Double.NaN);

        textLluvia.setText("Esperando sensor...");
        textEstado.setText("Esperando motor UDP...");
        textEstadoDatos.setText(
                "UDP: esperando datos en puerto 8888"
        );

        botonPower.setEnabled(false);

        sendExecutor = Executors.newSingleThreadExecutor();

        iniciarUDP(sesion);
        handler.post(vigilarDispositivos);
    }

    // ================= RECIBIR UDP =================
    private void iniciarUDP(int sesion) {
        new Thread(() -> {

            DatagramSocket localSocket = null;

            try {
                localSocket = new DatagramSocket(UDP_PORT);
                localSocket.setSoTimeout(1000);

                // Publicar el socket solo si esta sesión sigue activa.
                synchronized (this) {
                    if (!sesionActiva(sesion)) return;
                    udpSocket = localSocket;
                }

                byte[] buffer = new byte[4096];

                while (sesionActiva(sesion)
                        && !localSocket.isClosed()) {

                    DatagramPacket packet =
                            new DatagramPacket(
                                    buffer,
                                    buffer.length
                            );

                    try {
                        localSocket.receive(packet);
                    } catch (SocketTimeoutException e) {
                        continue;
                    }

                    // Descartar paquetes que puedan estar truncados.
                    if (packet.getLength() == buffer.length) {
                        continue;
                    }

                    String payload = new String(
                            packet.getData(),
                            packet.getOffset(),
                            packet.getLength(),
                            StandardCharsets.UTF_8
                    );

                    InetAddress address = packet.getAddress();
                    int port = packet.getPort();

                    handler.post(() -> {
                        if (!sesionActiva(sesion)
                                || textAltura == null) {
                            return;
                        }

                        procesarPaquete(
                                payload,
                                address,
                                port
                        );
                    });
                }

            } catch (Exception e) {
                if (sesionActiva(sesion)) {
                    Log.e(TAG, "Error UDP", e);

                    handler.post(() -> {
                        if (!sesionActiva(sesion)
                                || textEstadoDatos == null) {
                            return;
                        }

                        textEstadoDatos.setText(
                                "Error UDP: reabre la página"
                        );
                    });
                }

            } finally {
                if (localSocket != null) {
                    localSocket.close();
                }

                synchronized (this) {
                    if (udpSocket == localSocket) {
                        udpSocket = null;
                    }
                }
            }

        }, "SmartDry-UDP-Receive").start();
    }

    private boolean sesionActiva(int sesion) {
        return paginaActiva && generacion == sesion;
    }

    private void procesarPaquete(
            String payload,
            InetAddress address,
            int port) {

        try {
            JSONObject datos = new JSONObject(payload);

            switch (datos.getString("type")) {
                case "environment":
                    actualizarSensores(datos);
                    break;

                case "height":
                    actualizarAltura(datos);
                    break;

                case "motor":
                    actualizarMotor(datos, address, port);
                    break;

                default:
                    break;
            }

        } catch (Exception e) {
            Log.e(TAG, "Paquete UDP incorrecto", e);
        }
    }

    // ================= TEMPERATURA / HUMEDAD =================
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

    private void actualizarSensores(JSONObject datos)
            throws Exception {

        // Validar antes de actualizar la pantalla.
        boolean calibrado =
                datos.getBoolean("calibrated");

        double temperatura =
                datos.optDouble("temperature", Double.NaN);

        double humedadAire =
                datos.optDouble("humidity", Double.NaN);

        double humedadSonda =
                datos.optDouble("wetness", Double.NaN);

        boolean lluvia = false;

        boolean lluviaValida =
                calibrado
                        && Double.isFinite(humedadSonda)
                        && humedadSonda >= 0
                        && humedadSonda <= 100
                        && datos.has("rain")
                        && !datos.isNull("rain");

        if (lluviaValida) {
            lluvia = datos.getBoolean("rain");
        }

        mostrarTemperatura(temperatura);
        mostrarHumedad(humedadAire);

        ultimoEstadoSensores =
                SystemClock.elapsedRealtime();

        textEstadoDatos.setText(
                "UDP: datos de sensores recibidos"
        );

        if (!lluviaValida) {
            textLluvia.setText(
                    "Humedad: -- %\n"
                            + "Calibrar: A seco / B mojado"
            );

            textLluvia.setTextColor(
                    Color.parseColor("#64748B")
            );

            return;
        }

        textLluvia.setText(
                String.format(
                        Locale.getDefault(),
                        "Humedad: %.1f %%\n%s",
                        humedadSonda,
                        lluvia
                                ? "Posible lluvia: agua detectada"
                                : "Sin agua detectada"
                )
        );

        // 保留你要求的下雨红色提示
        textLluvia.setTextColor(
                Color.parseColor(
                        lluvia ? "#FF0000" : "#16834A"
                )
        );
    }

    // ================= ALTURA =================
    private void actualizarAltura(JSONObject datos)
            throws Exception {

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
    }

    // ================= ESTADO DEL MOTOR =================
    private void actualizarMotor(
            JSONObject datos,
            InetAddress address,
            int port) throws Exception {

        boolean nuevoEncendido = datos.getBoolean("on");
        boolean moviendo = datos.getBoolean("moving");
        long posicion = datos.getLong("position");
        long destino = datos.getLong("target");

        // 收到有效马达数据后记住它的地址
        motorAddress = address;
        motorPort = port;

        encendido = nuevoEncendido;

        ultimoEstadoMotor =
                SystemClock.elapsedRealtime();

        // 只有同一个命令编号的反馈才能确认本次命令。
        String ack = datos.optString("ack", "");

        if (pendingId != null
                && pendingId.equals(ack)
                && address.equals(pendingAddress)
                && port == pendingPort) {

            limpiarComando();
        }

        botonPower.setEnabled(pendingId == null);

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

        if (pendingId != null) {
            textEstado.setText("Esperando confirmación...");
            return;
        }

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
    }

    // ================= ENVIAR COMANDO =================
    private void enviarComandoMotor(String comando) {
        long ahora = SystemClock.elapsedRealtime();

        DatagramSocket socket = udpSocket;

        if (socket == null
                || socket.isClosed()
                || motorAddress == null
                || motorPort <= 0
                || ultimoEstadoMotor == 0
                || ahora - ultimoEstadoMotor >= 5000) {

            Toast.makeText(
                    requireContext(),
                    "Motor no conectado por UDP",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        if (pendingId != null) return;

        try {
            pendingId = UUID.randomUUID().toString();

            JSONObject datos = new JSONObject();
            datos.put("type", "command");
            datos.put("id", pendingId);
            datos.put("command", comando);

            pendingPayload = datos.toString();

            pendingAddress = motorAddress;
            pendingPort = motorPort;

            intentos = 0;

            botonPower.setEnabled(false);
            textEstado.setText("Enviando comando UDP...");

            reenviarComando();

        } catch (Exception e) {
            limpiarComando();
            Log.e(TAG, "Error al preparar comando", e);
        }
    }

    private void reenviarComando() {
        if (pendingId == null) return;

        intentos++;
        ultimoEnvio = SystemClock.elapsedRealtime();

        enviarUDP(
                pendingPayload,
                pendingAddress,
                pendingPort
        );
    }

    private void enviarUDP(
            String payload,
            InetAddress address,
            int port) {

        final DatagramSocket socket = udpSocket;
        final ExecutorService executor = sendExecutor;
        final int sesion = generacion;

        if (socket == null
                || socket.isClosed()
                || executor == null
                || executor.isShutdown()) {
            return;
        }

        executor.execute(() -> {
            if (!sesionActiva(sesion)) return;

            try {
                byte[] bytes = payload.getBytes(
                        StandardCharsets.UTF_8
                );

                DatagramPacket packet =
                        new DatagramPacket(
                                bytes,
                                bytes.length,
                                address,
                                port
                        );

                socket.send(packet);

            } catch (Exception e) {
                if (sesionActiva(sesion)) {
                    Log.e(TAG, "Error al enviar UDP", e);
                }
            }
        });
    }

    private void limpiarComando() {
        pendingId = null;
        pendingPayload = null;
        pendingAddress = null;
        pendingPort = 0;
        intentos = 0;
    }

    // ================= VIGILAR / REINTENTAR =================
    private final Runnable vigilarDispositivos =
            new Runnable() {

                @Override
                public void run() {
                    if (!paginaActiva || botonPower == null) return;

                    long ahora = SystemClock.elapsedRealtime();

                    boolean motorDisponible =
                            ultimoEstadoMotor != 0
                                    && ahora - ultimoEstadoMotor < 5000;

                    if (pendingId != null
                            && ahora - ultimoEnvio >= 1000) {

                        if (intentos < 3) {
                            // 重发同一编号，不生成新命令。
                            reenviarComando();

                        } else {
                            limpiarComando();

                            Toast.makeText(
                                    requireContext(),
                                    "Sin confirmación. "
                                            + "Comprueba el estado del motor.",
                                    Toast.LENGTH_LONG
                            ).show();

                            textEstado.setText(
                                    "Comando sin confirmar"
                            );
                        }
                    }

                    botonPower.setEnabled(
                            motorDisponible && pendingId == null
                    );

                    if (!motorDisponible) {
                        textEstado.setText("Motor sin conexión UDP");
                    }

                    if (ultimoEstadoSensores == 0
                            || ahora - ultimoEstadoSensores > 10000) {

                        mostrarTemperatura(Double.NaN);
                        mostrarHumedad(Double.NaN);

                        textLluvia.setText("Sensor sin conexión");
                        textLluvia.setTextColor(
                                Color.parseColor("#64748B")
                        );

                        textEstadoDatos.setText(
                                "UDP: esperando datos de sensores"
                        );
                    }

                    if (ultimoEstadoAltura == 0
                            || ahora - ultimoEstadoAltura > 5000) {

                        textAltura.setText("-- m");
                    }

                    handler.postDelayed(this, 500);
                }
            };

    // ================= CERRAR =================
    @Override
    public void onStop() {
        synchronized (this) {
            paginaActiva = false;
            generacion++;

            if (udpSocket != null) {
                udpSocket.close();
                udpSocket = null;
            }
        }

        handler.removeCallbacksAndMessages(null);

        if (sendExecutor != null) {
            sendExecutor.shutdownNow();
            sendExecutor = null;
        }

        limpiarComando();

        motorAddress = null;
        motorPort = 0;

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