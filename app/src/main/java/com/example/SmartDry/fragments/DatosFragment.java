package com.example.SmartDry.fragments;
import android.util.Log;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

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

public class DatosFragment extends Fragment {

    private RecyclerView recyclerPerchas;
    private AdaptadorPerchas adaptador;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {

        View view = inflater.inflate(
                R.layout.fragment_datos, container, false);
        Log.d("SmartDry", "DatosFragment creado correctamente");
        // Obtener RecyclerView del layout
        recyclerPerchas =
                view.findViewById(R.id.recyclerPerchas);

        // Configurar disposición vertical
        recyclerPerchas.setLayoutManager(
                new LinearLayoutManager(requireContext()));

        // Obtener Firestore
        FirebaseFirestore db =
                FirebaseFirestore.getInstance();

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

        // Asociar RecyclerView y adaptador
        recyclerPerchas.setAdapter(adaptador);

        return view;
    }

    @Override
    public void onStart() {
        super.onStart();

        Log.d("SmartDry", "DatosFragment onStart");

        if (adaptador != null) {
            adaptador.startListening();

            Log.d("SmartDry",
                    "FirestoreRecyclerAdapter iniciado");
        }
    }

    @Override
    public void onStop() {

        // Dejar de escuchar cambios
        if (adaptador != null) {
            adaptador.stopListening();
        }

        super.onStop();
    }

    @Override
    public void onDestroyView() {
        recyclerPerchas.setAdapter(null);
        recyclerPerchas = null;
        adaptador = null;
        super.onDestroyView();
    }
}