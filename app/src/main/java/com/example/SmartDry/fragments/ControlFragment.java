package com.example.SmartDry.fragments;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.SmartDry.R;

public class ControlFragment extends Fragment {

    private TextView textEstado;
    private TextView textAltura;
    private TextView textTemperatura;
    private TextView textHumedad;
    private Button botonPower;

    private boolean encendido = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {

        View view = inflater.inflate(R.layout.fragment_control, container, false);

        textEstado = view.findViewById(R.id.textEstado);
        textAltura = view.findViewById(R.id.textAltura);
        textTemperatura = view.findViewById(R.id.textTemperatura);
        textHumedad = view.findViewById(R.id.textHumedad);
        botonPower = view.findViewById(R.id.botonPower);

        // Datos de ejemplo
        textEstado.setText("● En reposo");
        textAltura.setText("Altura: 1.2 m");
        textTemperatura.setText("24 °C");
        textHumedad.setText("56 %");

        botonPower.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

                encendido = !encendido;

                if (encendido) {
                    textEstado.setText("● En funcionamiento");
                    botonPower.setText("⏻\n\nON");
                } else {
                    textEstado.setText("● En reposo");
                    botonPower.setText("⏻\n\nOFF");
                }
            }
        });

        return view;
    }
}