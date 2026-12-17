package com.example.SmartDry.activities;
import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Toast;
import android.widget.EditText;
import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.viewpager2.widget.ViewPager2;

import com.example.SmartDry.MiPagerAdapter;
import com.example.SmartDry.R;
import com.example.SmartDry.Usuarios;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;

import java.util.List;

public class MainActivity extends AppCompatActivity {

    // NUEVO: El servidor confirma el acceso a Perchas.
    private MiPagerAdapter adaptador;
    private ListenerRegistration escuchaRol;
    // NUEVO: Compartir el nombre con Perfil sin otra lectura de Firestore.
    private final MutableLiveData<String> nombrePerfil = new MutableLiveData<>();
    private String uidAdmin;
    private AlertDialog dialogoUsuarios;

    public LiveData<String> getNombrePerfil() {
        return nombrePerfil;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        View main = findViewById(R.id.main);

        ViewCompat.setOnApplyWindowInsetsListener(main, (v, insets) -> {
            Insets systemBars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars());

            v.setPadding(
                    systemBars.left,
                    systemBars.top,
                    systemBars.right,
                    systemBars.bottom
            );

            return insets;
        });


        // Action Bar
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        // MODIFICADO: Perchas se añade solo después de comprobar el rol.
        ViewPager2 viewPager = findViewById(R.id.viewpager);
        adaptador = new MiPagerAdapter(this);
        viewPager.setAdapter(adaptador);

        // TabLayout
        TabLayout tabs = findViewById(R.id.tabs);

        new TabLayoutMediator(tabs, viewPager,
                (tab, position) -> tab.setText(adaptador.getTitulo(position))).attach();

        // FloatingActionButton
        FloatingActionButton fab = findViewById(R.id.fab);
        viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                fab.setVisibility(position == 2 ? View.GONE : View.VISIBLE);
            }
        });

        fab.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

                Toast.makeText(
                        MainActivity.this,
                        "Acción rápida - próximamente",
                        Toast.LENGTH_SHORT
                ).show();
            }
        });
    }

    // NUEVO: Si el rol no está confirmado, solo se muestran Control y Perfil.
    @Override
    protected void onStart() {
        super.onStart();
        aplicarPermisos(null);
        FirebaseUser usuario = FirebaseAuth.getInstance().getCurrentUser();
        if (usuario == null) {
            finish();
            return;
        }

        escuchaRol = Usuarios.documentoUsuario(usuario).addSnapshotListener(
                MetadataChanges.INCLUDE, (doc, error) -> {
                    FirebaseUser actual = FirebaseAuth.getInstance().getCurrentUser();
                    boolean rolConfirmado = actual != null && usuario.getUid().equals(actual.getUid())
                            && error == null && doc != null
                            && !doc.getMetadata().isFromCache()
                            && !doc.getMetadata().hasPendingWrites();
                    // MODIFICADO: Inicializar también las sesiones restauradas y perfiles antiguos.
                    if (rolConfirmado && (!doc.exists() || !doc.contains("rol"))) {
                        Usuarios.inicializarRol(usuario);
                    }
                    aplicarPermisos(rolConfirmado && "admin".equals(doc.get("rol"))
                            ? usuario.getUid() : null);
                    if (rolConfirmado && doc.exists()) {
                        Object nombre = doc.get("displayName");
                        nombrePerfil.setValue(nombre instanceof String ? (String) nombre : null);
                    }
                });
    }

    @Override
    protected void onStop() {
        aplicarPermisos(null);
        if (escuchaRol != null) {
            escuchaRol.remove();
            escuchaRol = null;
        }
        super.onStop();
    }

    // NUEVO: Revocar también el menú y los diálogos al perder el permiso.
    private void aplicarPermisos(String uid) {
        uidAdmin = uid;
        adaptador.setAdministrador(uid != null);
        if (uid == null && dialogoUsuarios != null) {
            dialogoUsuarios.dismiss();
            dialogoUsuarios = null;
        }
        invalidateOptionsMenu();
    }

    private boolean esAdminActual() {
        FirebaseUser actual = FirebaseAuth.getInstance().getCurrentUser();
        return actual != null && actual.getUid().equals(uidAdmin);
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        menu.findItem(R.id.gestionarUsuarios).setVisible(esAdminActual());
        return super.onPrepareOptionsMenu(menu);
    }

    // NUEVO: Listar solo perfiles existentes y distinguir nombres iguales por UID.
    private void gestionarUsuarios() {
        if (!esAdminActual()) return;
        FirebaseFirestore.getInstance().collection("usuarios").get(Source.SERVER)
                .addOnSuccessListener(this, resultado -> {
                    if (!esAdminActual() || (dialogoUsuarios != null && dialogoUsuarios.isShowing())) return;
                    List<DocumentSnapshot> perfiles = resultado.getDocuments();
                    String[] etiquetas = new String[perfiles.size()];
                    for (int i = 0; i < perfiles.size(); i++) {
                        DocumentSnapshot perfil = perfiles.get(i);
                        Object nombre = perfil.get("displayName");
                        etiquetas[i] = (nombre instanceof String ? nombre : "Sin nombre")
                                + "\n" + perfil.getId();
                    }
                    dialogoUsuarios = new AlertDialog.Builder(this)
                            .setTitle(R.string.gestionar_usuarios)
                            .setItems(etiquetas, (d, i) -> editarUsuario(perfiles.get(i)))
                            .setNegativeButton(android.R.string.cancel, null).show();
                })
                .addOnFailureListener(this, e ->
                        Toast.makeText(this, R.string.perfil_error, Toast.LENGTH_LONG).show());
    }

    // NUEVO: Solo se edita displayName, sin modificar Authentication ni rol.
    private void editarUsuario(DocumentSnapshot perfil) {
        if (!esAdminActual()) return;
        EditText nombre = new EditText(this);
        nombre.setSingleLine();
        nombre.setHint("Nombre de usuario");
        if (perfil.get("displayName") instanceof String) nombre.setText(perfil.getString("displayName"));
        AlertDialog editor = new AlertDialog.Builder(this)
                .setTitle(perfil.getId()).setView(nombre)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Guardar", null).show();
        dialogoUsuarios = editor;
        editor.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (!esAdminActual()) return;
            String valor = nombre.getText().toString().trim();
            if (valor.isEmpty() || valor.length() > 128) {
                nombre.setError(getString(R.string.nombre_invalido));
                return;
            }
            v.setEnabled(false);
            perfil.getReference().update("displayName", valor)
                    .addOnSuccessListener(this, ok -> editor.dismiss())
                    .addOnFailureListener(this, e -> {
                        v.setEnabled(true);
                        Toast.makeText(this, R.string.perfil_error, Toast.LENGTH_LONG).show();
                    });
        });
    }

    // Mostrar menú en Toolbar
    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main, menu);
        return true;
    }

    // Seleccionar opciones del menú
    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();

        // NUEVO: Comprobar el permiso también al ejecutar la acción.
        if (id == R.id.gestionarUsuarios) {
            gestionarUsuarios();
            return true;
        }

        if (id == R.id.acercaDe) {
            lanzarAcercaDe();
            return true;
        }

        return super.onOptionsItemSelected(item);
    }

    // Abrir actividad Acerca de
    public void lanzarAcercaDe() {

        Intent i = new Intent(
                this,
                AcercaDeActivity.class);

        startActivity(i);
    }
}
