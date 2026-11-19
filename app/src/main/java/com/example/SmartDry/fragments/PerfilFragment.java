package com.example.SmartDry.fragments;

import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.collection.LruCache;
import androidx.fragment.app.Fragment;

import com.android.volley.RequestQueue;
import com.android.volley.toolbox.ImageLoader;
import com.android.volley.toolbox.NetworkImageView;
import com.android.volley.toolbox.Volley;

import com.example.SmartDry.R;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class PerfilFragment extends Fragment {

    private NetworkImageView fotoUsuario;
    private TextView nombreUsuario, correoUsuario;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {

        View view = inflater.inflate(
                R.layout.fragment_perfil, container, false);

        // Obtener los elementos del layout
        fotoUsuario = view.findViewById(R.id.fotoUsuario);
        nombreUsuario = view.findViewById(R.id.nombreUsuario);
        correoUsuario = view.findViewById(R.id.correoUsuario);

        // Obtener el usuario autenticado
        FirebaseUser usuario =
                FirebaseAuth.getInstance().getCurrentUser();

        // Inicialización Volley (código de la guía)
        RequestQueue colaPeticiones =
                Volley.newRequestQueue(requireContext());

        ImageLoader lectorImagenes = new ImageLoader(
                colaPeticiones,
                new ImageLoader.ImageCache() {

                    private final LruCache<String, Bitmap> cache =
                            new LruCache<String, Bitmap>(10);

                    public void putBitmap(String url, Bitmap bitmap) {
                        cache.put(url, bitmap);
                    }

                    public Bitmap getBitmap(String url) {
                        return cache.get(url);
                    }
                });

        if (usuario != null) {

            // Visualizar nombre
            String nombre = usuario.getDisplayName();

            nombreUsuario.setText(
                    nombre != null && !nombre.isEmpty()
                            ? nombre : "Usuario SmartDry");

            // Visualizar correo
            correoUsuario.setText(usuario.getEmail());

            // Visualizar fotografía de usuario
            Uri urlImagen = usuario.getPhotoUrl();

            if (urlImagen != null) {
                fotoUsuario.setImageUrl(
                        urlImagen.toString(), lectorImagenes);
            }
        }

        return view;
    }
}