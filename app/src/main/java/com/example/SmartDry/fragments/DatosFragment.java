
package com.example.SmartDry.fragments;

import android.app.AlertDialog;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.SmartDry.R;
import com.example.SmartDry.AdaptadorPerchas;
import com.example.SmartDry.model.Percha;

import com.firebase.ui.firestore.FirestoreRecyclerOptions;
import com.google.firebase.firestore.FieldPath;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import java.util.Locale;
import com.google.firebase.firestore.DocumentReference;
public class DatosFragment extends Fragment {

    private RecyclerView recyclerPerchas;
    private AdaptadorPerchas adaptador;
    private FirebaseFirestore db;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {

        View view = inflater.inflate(
                R.layout.fragment_datos, container, false);

        Log.d("SmartDry", "DatosFragment creado correctamente");

        // Obtener RecyclerView y botón
        recyclerPerchas = view.findViewById(R.id.recyclerPerchas);
        Button botonAnadir = view.findViewById(R.id.botonAnadirPercha);

        recyclerPerchas.setLayoutManager(
                new LinearLayoutManager(requireContext()));

        // Obtener Firestore
        db = FirebaseFirestore.getInstance();

        // Consulta a la colección perchas
        Query query = db.collection("perchas")
                .orderBy(FieldPath.documentId());

        // Configurar FirestoreRecyclerOptions
        FirestoreRecyclerOptions<Percha> opciones =
                new FirestoreRecyclerOptions.Builder<Percha>()
                        .setQuery(query, Percha.class)
                        .build();

        // Crear adaptador
        adaptador = new AdaptadorPerchas(
                opciones, requireContext());

        recyclerPerchas.setAdapter(adaptador);

        // Pulsar Editar en una percha
        adaptador.setOnPerchaClickListener(
                (idDocumento, percha) ->
                        mostrarDialogoPercha(idDocumento, percha));
        adaptador.setOnPerchaDeleteListener(
                idDocumento -> confirmarEliminarPercha(idDocumento));

        // Pulsar Añadir percha
        botonAnadir.setOnClickListener(v ->
                mostrarDialogoPercha(null, null));

        return view;
    }

    // Mostrar ventana para añadir o editar una percha
    private void mostrarDialogoPercha(
            String idDocumento, Percha percha) {

        boolean editando = percha != null;

        // Crear formulario desde Java, sin nuevo XML
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);

        int margen = (int) (24 * getResources()
                .getDisplayMetrics().density);

        layout.setPadding(margen, 12, margen, 0);

        // ID de percha: solo informativo
        // Nombre visible de la percha
        EditText editId = new EditText(requireContext());
        editId.setHint("Nombre de la percha");
        editId.setSingleLine(true);

        if (editando) {
            editId.setText(percha.getId());
        } else {
            editId.setText("Percha nueva");
        }

        layout.addView(editId);

        // Nombre de la prenda
        EditText editNombre = new EditText(requireContext());
        editNombre.setHint("Nombre de la prenda");
        editNombre.setSingleLine(true);
        layout.addView(editNombre);

        // URL de la imagen
        EditText editImagen = new EditText(requireContext());
        editImagen.setHint("URL de imagen (opcional)");
        editImagen.setSingleLine(true);
        layout.addView(editImagen);

        // Estado
        CheckBox checkOcupada = new CheckBox(requireContext());
        checkOcupada.setText("Percha ocupada");
        layout.addView(checkOcupada);

        // Cargar los datos actuales al editar
        if (editando) {

            editNombre.setText(percha.getNombre());

            String imagen = percha.getImagen();

            if (imagen != null && !imagen.equals("default")) {
                editImagen.setText(imagen);
            }

            checkOcupada.setChecked(percha.isOcupada());

        } else {

            editNombre.setText("Sin prenda");
            checkOcupada.setChecked(false);
        }

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(editando ? "Editar percha" : "Añadir percha")
                .setView(layout)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Guardar", null)
                .create();

        // Evita cerrar el diálogo antes de validar y guardar
        dialog.setOnShowListener(ignored -> {

            Button botonGuardar =
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE);

            botonGuardar.setOnClickListener(v -> {
                String id = editId.getText().toString().trim();

                if (id.isEmpty()) {
                    editId.setError("Introduce un nombre de percha");
                    return;
                }

                String nombre =
                        editNombre.getText().toString().trim();

                String imagen =
                        editImagen.getText().toString().trim();

                boolean ocupada = checkOcupada.isChecked();

                // Validar nombre
                if (nombre.isEmpty()) {
                    editNombre.setError("Introduce un nombre");
                    return;
                }

                // Usar imagen por defecto
                if (imagen.isEmpty()) {
                    imagen = "default";
                } else if (!imagen.startsWith("https://")) {
                    editImagen.setError("Introduce una URL HTTPS");
                    return;
                }
                final String nombreFinal = nombre;
                final String imagenFinal = imagen;
                botonGuardar.setEnabled(false);

                if (editando) {

                    // Conservar el ID de la percha


                    Percha nuevaPercha =
                            new Percha(id, nombre, imagen, ocupada);

                    // Actualizar el documento original
                    db.collection("perchas")
                            .document(idDocumento)
                            .set(nuevaPercha)
                            .addOnSuccessListener(unused -> {
                                if (isAdded()) {
                                    Toast.makeText(
                                            requireContext(),
                                            "Percha actualizada",
                                            Toast.LENGTH_SHORT).show();
                                }
                                dialog.dismiss();
                            })
                            .addOnFailureListener(e -> {
                                botonGuardar.setEnabled(true);
                                Log.e("SmartDry", "Error al editar", e);

                                if (isAdded()) {
                                    Toast.makeText(
                                            requireContext(),
                                            "Error al actualizar percha",
                                            Toast.LENGTH_LONG).show();
                                }
                            });

                } else {

                    Percha nuevaPercha =
                            new Percha(id, nombreFinal, imagenFinal, ocupada);

                    db.collection("perchas")
                            .add(nuevaPercha)
                            .addOnSuccessListener(documentReference -> {

                                if (isAdded()) {
                                    Toast.makeText(
                                            requireContext(),
                                            "Percha añadida",
                                            Toast.LENGTH_SHORT).show();
                                }

                                dialog.dismiss();
                            })
                            .addOnFailureListener(e -> {

                                botonGuardar.setEnabled(true);
                                Log.e("SmartDry", "Error al añadir percha", e);

                                if (isAdded()) {
                                    Toast.makeText(
                                            requireContext(),
                                            "Error al añadir percha",
                                            Toast.LENGTH_LONG).show();
                                }
                            });
                }

            });
        });

        dialog.show();
    }
    private void confirmarEliminarPercha(String idDocumento) {

        new AlertDialog.Builder(requireContext())
                .setTitle("Eliminar percha")
                .setMessage("¿Seguro que quieres eliminar esta percha?")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Eliminar", (dialog, which) -> {

                    db.collection("perchas")
                            .document(idDocumento)
                            .delete()
                            .addOnSuccessListener(unused -> {

                                if (isAdded()) {
                                    Toast.makeText(
                                            requireContext(),
                                            "Percha eliminada",
                                            Toast.LENGTH_SHORT
                                    ).show();
                                }

                            })
                            .addOnFailureListener(e -> {

                                Log.e("SmartDry",
                                        "Error al eliminar percha", e);

                                if (isAdded()) {
                                    Toast.makeText(
                                            requireContext(),
                                            "Error al eliminar: " + e.getMessage(),
                                            Toast.LENGTH_LONG
                                    ).show();
                                }
                            });
                })
                .show();
    }
    @Override
    public void onStart() {
        super.onStart();

        Log.d("SmartDry", "DatosFragment onStart");

        if (adaptador != null) {
            adaptador.startListening();
        }
    }

    @Override
    public void onStop() {

        if (adaptador != null) {
            adaptador.stopListening();
        }

        super.onStop();
    }

    @Override
    public void onDestroyView() {

        if (recyclerPerchas != null) {
            recyclerPerchas.setAdapter(null);
        }

        recyclerPerchas = null;
        adaptador = null;

        super.onDestroyView();
    }
}
