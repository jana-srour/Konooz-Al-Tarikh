package com.novera.konooz_al_islam.ui.contact;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import androidx.fragment.app.Fragment;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.novera.konooz_al_islam.R;

public class ContactUsFragment extends Fragment {

    public ContactUsFragment() {
        // Required empty public constructor
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        // Inflate the layout for this fragment
        View root = inflater.inflate(R.layout.fragment_contact, container, false);

        // Make email clickable
        TextView emailText = root.findViewById(R.id.contactEmail);
        emailText.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_SENDTO);
            intent.setData(Uri.parse("mailto:")); // only email apps
            intent.putExtra(Intent.EXTRA_EMAIL, new String[]{"Novera.labs1@gmail.com"});
            intent.putExtra(Intent.EXTRA_SUBJECT, "ملاحظات تطبيق كنوز التاريخ");
            if (intent.resolveActivity(requireActivity().getPackageManager()) != null) {
                startActivity(intent);
            }
        });

        return root;
    }
}
