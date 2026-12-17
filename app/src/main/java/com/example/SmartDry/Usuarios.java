package com.example.SmartDry;

import android.util.Log;

import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.HashMap;
import java.util.Map;

public final class Usuarios {
    private Usuarios() {
    }

    public static DocumentReference documentoUsuario(FirebaseUser usuario) {
        return FirebaseFirestore.getInstance().collection("usuarios").document(usuario.getUid());
    }

    public static void inicializarRol(FirebaseUser usuario) {
        DocumentReference referencia = documentoUsuario(usuario);
        referencia.getFirestore().runTransaction(transaccion -> {
            DocumentSnapshot documento = transaccion.get(referencia);
            if (!documento.contains("rol")) {
                Map<String, Object> datos = new HashMap<>();
                datos.put("rol", "usuario");
                if (!documento.contains("displayName") && usuario.getDisplayName() != null) {
                    datos.put("displayName", usuario.getDisplayName());
                }
                transaccion.set(referencia, datos, SetOptions.merge());
            }
            return null;
        }).addOnFailureListener(error -> Log.w("SmartDry", "Error al inicializar el rol", error));
    }
}
