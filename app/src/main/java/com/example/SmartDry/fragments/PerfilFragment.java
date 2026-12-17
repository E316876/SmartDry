package com.example.SmartDry.fragments;


import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.collection.LruCache;
import androidx.fragment.app.Fragment;

import com.android.volley.RequestQueue;
import com.android.volley.toolbox.ImageLoader;
import com.android.volley.toolbox.NetworkImageView;
import com.android.volley.toolbox.Volley;

import com.example.SmartDry.R;
import com.example.SmartDry.Usuarios;
import com.example.SmartDry.activities.MainActivity;
import com.google.firebase.firestore.SetOptions;
import java.util.Collections;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserInfo;
import com.google.firebase.auth.UserProfileChangeRequest;

public class PerfilFragment extends Fragment {

    private NetworkImageView fotoUsuario;
    private TextView nombreUsuario, correoUsuario;
    private ImageLoader lectorImagenes;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {

        View view = inflater.inflate(
                R.layout.fragment_perfil, container, false);

        fotoUsuario = view.findViewById(R.id.fotoUsuario);
        nombreUsuario = view.findViewById(R.id.nombreUsuario);
        correoUsuario = view.findViewById(R.id.correoUsuario);

        Button botonEditar =
                view.findViewById(R.id.botonEditarPerfil);

        Button botonPassword =
                view.findViewById(R.id.botonCambiarPassword);

        // Inicializar Volley para mostrar la foto
        RequestQueue colaPeticiones =
                Volley.newRequestQueue(requireContext());

        lectorImagenes = new ImageLoader(
                colaPeticiones,
                new ImageLoader.ImageCache() {

                    private final LruCache<String, Bitmap> cache =
                            new LruCache<>(10);

                    @Override
                    public void putBitmap(String url, Bitmap bitmap) {
                        cache.put(url, bitmap);
                    }

                    @Override
                    public Bitmap getBitmap(String url) {
                        return cache.get(url);
                    }
                });

        // Mostrar los datos actuales
        mostrarUsuario();

        // Editar nombre
        botonEditar.setOnClickListener(v ->
                mostrarDialogoEditarPerfil());

        // Mostrar esta opción solo si tiene contraseña Firebase
        FirebaseUser usuario =
                FirebaseAuth.getInstance().getCurrentUser();

        boolean tienePassword = false;

        if (usuario != null) {
            for (UserInfo proveedor : usuario.getProviderData()) {
                if ("password".equals(proveedor.getProviderId())) {
                    tienePassword = true;
                    break;
                }
            }
        }

        botonPassword.setVisibility(
                tienePassword ? View.VISIBLE : View.GONE);

        botonPassword.setOnClickListener(v ->
                confirmarRestablecerPassword());

        return view;
    }

    // NUEVO: Mostrar los cambios del administrador sin modificar la cuenta de Auth.
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        MainActivity actividad = (MainActivity) requireActivity();
        actividad.getNombrePerfil().observe(getViewLifecycleOwner(), nombre -> {
            if (nombre != null && !nombre.trim().isEmpty()) nombreUsuario.setText(nombre);
            else mostrarUsuario();
        });
    }

    // Mostrar datos de Firebase Authentication
    private void mostrarUsuario() {

        FirebaseUser usuario =
                FirebaseAuth.getInstance().getCurrentUser();

        if (usuario == null) {
            nombreUsuario.setText("Usuario no identificado");
            correoUsuario.setText("");
            return;
        }

        String nombre = usuario.getDisplayName();

        if (nombre == null || nombre.trim().isEmpty()) {
            nombre = "Usuario SmartDry";
        }

        nombreUsuario.setText(nombre);
        correoUsuario.setText(
                usuario.getEmail() != null
                        ? usuario.getEmail() : "");

        Uri urlImagen = usuario.getPhotoUrl();

        if (urlImagen != null) {
            fotoUsuario.setImageUrl(
                    urlImagen.toString(), lectorImagenes);
        } else {
            fotoUsuario.setImageUrl("", lectorImagenes);
        }
    }

    // Abrir ventana de edición
    private void mostrarDialogoEditarPerfil() {

        FirebaseUser usuario =
                FirebaseAuth.getInstance().getCurrentUser();

        if (usuario == null) {
            Toast.makeText(
                    requireContext(),
                    "No hay usuario autenticado",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        EditText editNombre = new EditText(requireContext());
        editNombre.setHint("Nombre de usuario");
        editNombre.setSingleLine(true);
        // MODIFICADO: Editar el nombre visible, incluido el guardado en Firestore.
        editNombre.setText(nombreUsuario.getText());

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
                        .setTitle("Editar perfil")
                        .setView(layout)
                        .setNegativeButton("Cancelar", null)
                        .setPositiveButton("Guardar", null)
                        .create();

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

                guardar.setEnabled(false);

                // Actualizar Firebase Authentication
                UserProfileChangeRequest cambios =
                        new UserProfileChangeRequest.Builder()
                                .setDisplayName(nuevoNombre)
                                .build();

                usuario.updateProfile(cambios)
                        // NUEVO: Conservar rol y los demás campos al guardar el nombre.
                        .onSuccessTask(ok -> Usuarios.documentoUsuario(usuario).set(
                                Collections.singletonMap("displayName", nuevoNombre), SetOptions.merge()))
                        .addOnSuccessListener(unused -> {

                            if (isAdded()) {
                                mostrarUsuario();

                                Toast.makeText(
                                        requireContext(),
                                        "Perfil actualizado",
                                        Toast.LENGTH_SHORT).show();
                            }

                            dialog.dismiss();
                        })
                        .addOnFailureListener(e -> {

                            guardar.setEnabled(true);

                            if (isAdded()) {
                                Toast.makeText(
                                        requireContext(),
                                        "Error: " + e.getMessage(),
                                        Toast.LENGTH_LONG).show();
                            }
                        });
            });
        });

        dialog.show();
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
                                            "Error: " + e.getMessage(),
                                            Toast.LENGTH_LONG).show();
                                }
                            });
                })
                .show();
    }
}
