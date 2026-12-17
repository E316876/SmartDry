package com.example.SmartDry;
import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.viewpager2.adapter.FragmentStateAdapter;

import com.example.SmartDry.fragments.ControlFragment;
import com.example.SmartDry.fragments.DatosFragment;
import com.example.SmartDry.fragments.PerfilFragment;

public class MiPagerAdapter extends FragmentStateAdapter {
    // NUEVO: Control y Perfil conservan su identidad al mostrar u ocultar Perchas.
    private boolean administrador;


    public MiPagerAdapter(FragmentActivity activity) {
        super(activity);
    }

    @Override
    public int getItemCount() {
        return administrador ? 3 : 2;
    }

    public void setAdministrador(boolean administrador) {
        if (this.administrador == administrador) return;
        this.administrador = administrador;
        if (administrador) {
            notifyItemInserted(0);
        } else {
            notifyItemRemoved(0);
        }
    }

    public int getTitulo(int position) {
        if (administrador && position == 0) return R.string.tab_datos;
        return position == getItemCount() - 1 ? R.string.tab_perfil : R.string.tab_control;
    }

    @Override
    public long getItemId(int position) {
        return getTitulo(position);
    }

    @Override
    public boolean containsItem(long itemId) {
        return itemId == R.string.tab_control || itemId == R.string.tab_perfil
                || (administrador && itemId == R.string.tab_datos);
    }

    @Override
    @NonNull
    public Fragment createFragment(int position) {

        int titulo = getTitulo(position);
        if (titulo == R.string.tab_datos) return new DatosFragment();
        if (titulo == R.string.tab_perfil) return new PerfilFragment();
        return new ControlFragment();
    }
}
