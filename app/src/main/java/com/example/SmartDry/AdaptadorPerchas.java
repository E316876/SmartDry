package com.example.SmartDry;
import android.content.Context;
import android.graphics.Bitmap;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Button;
import androidx.annotation.NonNull;
import androidx.collection.LruCache;
import androidx.recyclerview.widget.RecyclerView;

import com.android.volley.RequestQueue;
import com.android.volley.toolbox.ImageLoader;
import com.android.volley.toolbox.NetworkImageView;
import com.android.volley.toolbox.Volley;

import com.example.SmartDry.R;
import com.example.SmartDry.model.Percha;

import com.firebase.ui.firestore.FirestoreRecyclerAdapter;
import com.firebase.ui.firestore.FirestoreRecyclerOptions;
import android.util.Log;
import com.google.firebase.firestore.FirebaseFirestoreException;
public class AdaptadorPerchas extends
        FirestoreRecyclerAdapter<Percha, AdaptadorPerchas.ViewHolder> {

    private final ImageLoader lectorImagenes;

    // Constructor del adaptador
    public AdaptadorPerchas(
            @NonNull FirestoreRecyclerOptions<Percha> options,
            Context context) {

        super(options);

        // Volley: cargar imágenes desde Internet
        RequestQueue colaPeticiones =
                Volley.newRequestQueue(context.getApplicationContext());

        lectorImagenes = new ImageLoader(
                colaPeticiones,
                new ImageLoader.ImageCache() {

                    private final LruCache<String, Bitmap> cache =
                            new LruCache<String, Bitmap>(10);

                    @Override
                    public void putBitmap(String url, Bitmap bitmap) {
                        cache.put(url, bitmap);
                    }

                    @Override
                    public Bitmap getBitmap(String url) {
                        return cache.get(url);
                    }
                });
    }

    // Crear cada elemento de la lista
    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent, int viewType) {

        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.elemento_percha, parent, false);

        return new ViewHolder(view);
    }

    // Mostrar los datos recibidos desde Firestore
    @Override
    protected void onBindViewHolder(
            @NonNull ViewHolder holder,
            int position,
            @NonNull Percha percha) {

        // Obtener el ID real del documento
        String idDocumento =
                getSnapshots().getSnapshot(position).getId();

        // Mostrar datos
        holder.personaliza(percha, idDocumento, lectorImagenes);

        // Botón Editar
        holder.botonEditarPercha.setOnClickListener(v -> {

            if (listener != null) {
                listener.onClick(idDocumento, percha);
            }

        });

        // Botón Eliminar
        holder.botonEliminarPercha.setOnClickListener(v -> {

            if (deleteListener != null) {
                deleteListener.onDelete(idDocumento);
            }

        });
    }
    // ViewHolder: elementos de una tarjeta
    public static class ViewHolder
            extends RecyclerView.ViewHolder {

        private final NetworkImageView imagenPercha;
        private final TextView textIdPercha;
        private final TextView textNombrePrenda;
        private final TextView textEstadoPercha;
        private final Button botonEditarPercha;
        private final Button botonEliminarPercha;
        public ViewHolder(@NonNull View itemView) {
            super(itemView);

            imagenPercha =
                    itemView.findViewById(R.id.imagenPercha);

            textIdPercha =
                    itemView.findViewById(R.id.textIdPercha);

            textNombrePrenda =
                    itemView.findViewById(R.id.textNombrePrenda);

            textEstadoPercha =
                    itemView.findViewById(R.id.textEstadoPercha);

            botonEditarPercha =
                    itemView.findViewById(R.id.botonEditarPercha);
            botonEliminarPercha =
                    itemView.findViewById(R.id.botonEliminarPercha);

        }

        // Personalizar la tarjeta con datos de Firestore
        public void personaliza(
                Percha percha,
                String idDocumento,
                ImageLoader lectorImagenes) {

            // 1. ID de la percha
            String id = percha.getId();

            if (id == null || id.isEmpty()) {
                id = idDocumento;
            }



            if (id == null || id.isEmpty()) {
                id = "Percha sin nombre";
            }

            textIdPercha.setText(id);
            // 2. Nombre de la prenda
            String nombre = percha.getNombre();

            if (nombre == null || nombre.isEmpty()) {
                nombre = "Sin prenda";
            }

            textNombrePrenda.setText(nombre);

            // 3. Estado de la percha
            if (percha.isOcupada()) {

                textEstadoPercha.setText("● Ocupada");
                textEstadoPercha.setTextColor(0xFF22C55E);

            } else {

                textEstadoPercha.setText("● Vacía");
                textEstadoPercha.setTextColor(0xFF94A3B8);
            }

            // 4. Mostrar imagen
            String imagen = percha.getImagen();

            imagenPercha.setDefaultImageResId(
                    R.drawable.percha_vacia);

            imagenPercha.setErrorImageResId(
                    R.drawable.percha_vacia);

            if (imagen == null
                    || imagen.isEmpty()
                    || imagen.equals("default")) {

                // Usar la imagen local de percha vacía
                imagenPercha.setImageUrl("", lectorImagenes);

            } else if (imagen.startsWith("https://")
                    || imagen.startsWith("http://")) {

                // Cargar imagen de Internet con Volley
                imagenPercha.setImageUrl(
                        imagen, lectorImagenes);

            } else {

                // Valor no reconocido: usar imagen por defecto
                imagenPercha.setImageUrl("", lectorImagenes);
            }
        }
    }
    @Override
    public void onDataChanged() {
        super.onDataChanged();

        Log.d("SmartDry",
                "Número de perchas: " + getItemCount());
    }

    @Override
    public void onError(
            @NonNull FirebaseFirestoreException e) {

        super.onError(e);

        Log.e("SmartDry", "Error al leer Firestore", e);
    }
    // Escuchador para pulsar una percha
    public interface OnPerchaClickListener {
        void onClick(String idDocumento, Percha percha);
    }

    private OnPerchaClickListener listener;

    public void setOnPerchaClickListener(
            OnPerchaClickListener listener) {
        this.listener = listener;
    }
    public interface OnPerchaDeleteListener {
        void onDelete(String idDocumento);
    }

    private OnPerchaDeleteListener deleteListener;

    public void setOnPerchaDeleteListener(
            OnPerchaDeleteListener listener) {
        this.deleteListener = listener;
    }
}