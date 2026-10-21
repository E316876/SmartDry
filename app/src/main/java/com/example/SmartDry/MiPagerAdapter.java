package com.example.SmartDry;
import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.viewpager2.adapter.FragmentStateAdapter;

public class MiPagerAdapter extends FragmentStateAdapter {

    public MiPagerAdapter(FragmentActivity activity) {
        super(activity);
    }

    @Override
    public int getItemCount() {
        return 3;
    }

    @Override
    @NonNull
    public Fragment createFragment(int position) {

        switch (position) {

            case 0:
                return new DatosFragment();

            case 1:
                return new ControlFragment();

            case 2:
                return new PerfilFragment();
        }

        return new DatosFragment();
    }
}
