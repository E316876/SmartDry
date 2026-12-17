package com.example.SmartDry.fragments;


import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.widget.ViewPager2;

import com.example.SmartDry.R;
import com.example.SmartDry.Usuarios;
import com.example.SmartDry.activities.LoginActivity;
import com.example.SmartDry.activities.MainActivity;
import com.firebase.ui.auth.AuthUI;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserInfo;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.Source;

import java.util.Collections;
import java.util.Locale;

public class PerfilFragment extends Fragment {

    private TextView inicialUsuario, nombreUsuario, correoUsuario, estadoPerfil;
    private Button botonEditar, botonPassword;
    private AlertDialog dialogoEdicion;
    private final FirebaseAuth.AuthStateListener cambiosSesion =
            auth -> cargarPerfil(auth.getCurrentUser());

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {

        View view = inflater.inflate(
                R.layout.fragment_perfil, container, false);

        inicialUsuario = view.findViewById(R.id.inicialUsuario);
        nombreUsuario = view.findViewById(R.id.nombreUsuario);
        correoUsuario = view.findViewById(R.id.correoUsuario);
        estadoPerfil = view.findViewById(R.id.estadoPerfil);

        botonEditar = view.findViewById(R.id.botonEditarPerfil);
        botonPassword = view.findViewById(R.id.botonCambiarPassword);

        botonEditar.setEnabled(false);
        botonPassword.setEnabled(false);
        view.findViewById(R.id.botonDispositivos).setOnClickListener(v -> {
            ViewPager2 paginas = requireActivity().findViewById(R.id.viewpager);
            paginas.setCurrentItem(0);
        });
        view.findViewById(R.id.botonNotificaciones)
                .setOnClickListener(v -> abrirNotificaciones());
        view.findViewById(R.id.botonCerrarSesion)
                .setOnClickListener(v -> cerrarSesion(v));
        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        FirebaseAuth.getInstance().addAuthStateListener(cambiosSesion);
        MainActivity actividad = (MainActivity) requireActivity();
        actividad.getNombrePerfil().observe(getViewLifecycleOwner(), nombre -> {
            FirebaseUser usuario = FirebaseAuth.getInstance().getCurrentUser();
            if (usuario != null && estadoPerfil.getVisibility() == View.GONE
                    && botonEditar.isEnabled()) {
                mostrarNombre(usuario, nombre == null ? usuario.getDisplayName() : nombre);
            }
        });
    }

    @Override
    public void onDestroyView() {
        FirebaseAuth.getInstance().removeAuthStateListener(cambiosSesion);
        if (dialogoEdicion != null) {
            dialogoEdicion.dismiss();
        }
        super.onDestroyView();
    }

    private DocumentReference documentoPerfil(FirebaseUser usuario) {
        return Usuarios.documentoUsuario(usuario);
    }

    private boolean esSesionActual(FirebaseUser usuario) {
        FirebaseUser actual = FirebaseAuth.getInstance().getCurrentUser();
        return actual != null && actual.getUid().equals(usuario.getUid());
    }

    private void cargarPerfil(@Nullable FirebaseUser usuario) {
        View vista = getView();
        if (vista == null) {
            return;
        }
        if (dialogoEdicion != null) {
            dialogoEdicion.dismiss();
        }
        botonEditar.setEnabled(false);
        botonEditar.setText(R.string.perfil_cuenta);
        correoUsuario.setText(usuario == null ? null : usuario.getEmail());
        actualizarIdentidad(usuario == null ? null : usuario.getDisplayName());

        boolean tienePassword = false;

        if (usuario != null) {
            for (UserInfo proveedor : usuario.getProviderData()) {
                if ("password".equals(proveedor.getProviderId())) {
                    tienePassword = true;
                    break;
                }
            }
        }

        botonPassword.setEnabled(usuario != null);
        boolean permiteRestablecer = tienePassword;
        botonPassword.setOnClickListener(v -> {
            if (permiteRestablecer) {
                confirmarRestablecerPassword();
            } else {
                new AlertDialog.Builder(requireContext())
                        .setTitle(R.string.perfil_configuracion)
                        .setMessage(R.string.perfil_configuracion_proveedor)
                        .setPositiveButton(android.R.string.ok, null)
                        .show();
            }
        });

        if (usuario == null) {
            mostrarEstado(R.string.perfil_sin_sesion);
            return;
        }

        mostrarEstado(R.string.perfil_cargando);
        documentoPerfil(usuario).get(Source.SERVER)
                .addOnSuccessListener(documento -> {
                    if (getView() != vista || !esSesionActual(usuario)) {
                        return;
                    }
                    Object nombreGuardado = documento.get("displayName");
                    String nombre = nombreGuardado instanceof String
                            ? (String) nombreGuardado : usuario.getDisplayName();
                    mostrarNombre(usuario, nombre);
                })
                .addOnFailureListener(error -> {
                    Log.w("SmartDry", "Error al cargar el perfil", error);
                    if (getView() != vista || !esSesionActual(usuario)) {
                        return;
                    }
                    mostrarEstado(R.string.perfil_error_lectura);
                    botonEditar.setText(R.string.perfil_reintentar);
                    botonEditar.setOnClickListener(v -> cargarPerfil(
                            FirebaseAuth.getInstance().getCurrentUser()));
                    botonEditar.setEnabled(true);
                });
    }

    private void mostrarNombre(FirebaseUser usuario, @Nullable String nombre) {
        actualizarIdentidad(nombre);
        estadoPerfil.setVisibility(View.GONE);
        botonEditar.setOnClickListener(v -> mostrarDialogoEditarPerfil(usuario, nombre));
        botonEditar.setEnabled(true);
    }

    private void actualizarIdentidad(@Nullable String nombre) {
        String visible = nombre == null || nombre.trim().isEmpty()
                ? getString(R.string.perfil_usuario) : nombre.trim();
        nombreUsuario.setText(visible);
        int finInicial = visible.offsetByCodePoints(0, 1);
        inicialUsuario.setText(visible.substring(0, finInicial).toUpperCase(Locale.getDefault()));
    }

    private void mostrarEstado(int mensaje) {
        estadoPerfil.setText(mensaje);
        estadoPerfil.setVisibility(View.VISIBLE);
    }

    private void abrirNotificaciones() {
        String paquete = requireContext().getPackageName();
        Intent destino = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, paquete)
                : new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", paquete, null));
        startActivity(destino);
    }

    private void cerrarSesion(View boton) {
        boton.setEnabled(false);
        AuthUI.getInstance().signOut(requireContext()).addOnCompleteListener(tarea -> {
            if (getView() == null || !boton.isAttachedToWindow()) {
                return;
            }
            if (!tarea.isSuccessful() && FirebaseAuth.getInstance().getCurrentUser() != null) {
                boton.setEnabled(true);
                Toast.makeText(requireContext(), R.string.perfil_error_salida,
                        Toast.LENGTH_LONG).show();
                return;
            }
            Intent login = new Intent(requireContext(), LoginActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(login);
        });
    }

    private void mostrarDialogoEditarPerfil(FirebaseUser usuario, @Nullable String nombre) {
        if (!esSesionActual(usuario)) {
            cargarPerfil(FirebaseAuth.getInstance().getCurrentUser());
            return;
        }

        EditText editNombre = new EditText(requireContext());
        editNombre.setHint(R.string.perfil_nombre);
        editNombre.setSingleLine(true);
        editNombre.setText(nombre);

        int padding = (int) (24 *
                getResources().getDisplayMetrics().density);

        android.widget.LinearLayout layout =
                new android.widget.LinearLayout(requireContext());

        layout.setOrientation(
                android.widget.LinearLayout.VERTICAL);

        layout.setPadding(padding, 12, padding, 0);
        layout.addView(editNombre);

        AlertDialog dialog =
                new AlertDialog.Builder(requireContext())
                        .setTitle(R.string.perfil_editar)
                        .setView(layout)
                        .setNegativeButton("Cancelar", null)
                        .setPositiveButton("Guardar", null)
                        .create();

        dialogoEdicion = dialog;
        dialog.setOnDismissListener(ignored -> {
            if (dialogoEdicion == dialog) {
                dialogoEdicion = null;
            }
        });
        dialog.setOnShowListener(ignored -> {

            Button guardar =
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE);

            guardar.setOnClickListener(v -> {

                String nuevoNombre =
                        editNombre.getText().toString().trim();

                if (nuevoNombre.isEmpty() || nuevoNombre.length() > 128) {
                    editNombre.setError(getString(R.string.nombre_invalido));
                    return;
                }

                if (!esSesionActual(usuario)) {
                    cargarPerfil(FirebaseAuth.getInstance().getCurrentUser());
                    return;
                }
                guardarPerfil(usuario, nuevoNombre, dialog, editNombre, guardar);
            });
        });

        dialog.show();
    }

    private void guardarPerfil(FirebaseUser usuario, String nombre, AlertDialog dialog,
                               EditText editNombre, Button guardar) {
        Button cancelar = dialog.getButton(AlertDialog.BUTTON_NEGATIVE);
        guardar.setEnabled(false);
        cancelar.setEnabled(false);
        editNombre.setEnabled(false);
        editNombre.setError(null);
        dialog.setCancelable(false);

        DocumentReference documento = documentoPerfil(usuario);
        documento.getFirestore().runTransaction(transaccion -> {
                    transaccion.set(documento, Collections.singletonMap("displayName", nombre),
                            SetOptions.merge());
                    return null;
                })
                .addOnSuccessListener(unused -> {
                    if (dialogoEdicion == dialog && getView() != null && esSesionActual(usuario)) {
                        mostrarNombre(usuario, nombre);
                        dialog.dismiss();
                        Toast.makeText(requireContext(), R.string.perfil_guardado,
                                Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnFailureListener(error -> {
                    Log.w("SmartDry", "Error al guardar el perfil", error);
                    if (dialogoEdicion == dialog && getView() != null && esSesionActual(usuario)) {
                        dialog.setCancelable(true);
                        cancelar.setEnabled(true);
                        guardar.setEnabled(true);
                        editNombre.setEnabled(true);
                        editNombre.requestFocus();
                        editNombre.setError(getString(R.string.perfil_error_guardado));
                    }
                });
    }

    // Confirmar el envío de un correo de restablecimiento
    private void confirmarRestablecerPassword() {

        FirebaseUser usuario =
                FirebaseAuth.getInstance().getCurrentUser();

        if (usuario == null || usuario.getEmail() == null) {
            return;
        }

        String correo = usuario.getEmail();

        new AlertDialog.Builder(requireContext())
                .setTitle("Restablecer contraseña")
                .setMessage(
                        "¿Enviar un enlace de restablecimiento a "
                                + correo + "?")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Enviar", (dialog, which) -> {

                    FirebaseAuth.getInstance()
                            .sendPasswordResetEmail(correo)
                            .addOnSuccessListener(unused -> {

                                if (isAdded()) {
                                    Toast.makeText(
                                            requireContext(),
                                            "Correo enviado",
                                            Toast.LENGTH_LONG).show();
                                }
                            })
                            .addOnFailureListener(e -> {

                                if (isAdded()) {
                                    Toast.makeText(
                                            requireContext(),
                                            R.string.perfil_error_password,
                                            Toast.LENGTH_LONG).show();
                                }
                            });
                })
                .show();
    }
}
