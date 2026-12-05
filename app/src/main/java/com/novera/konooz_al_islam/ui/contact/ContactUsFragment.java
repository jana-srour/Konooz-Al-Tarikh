package com.novera.konooz_al_islam.ui.contact;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;

import com.novera.konooz_al_islam.R;

public class ContactUsFragment extends Fragment {

    public ContactUsFragment() {
        // Required empty public constructor
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_contact, container, false);

        TextView emailText = root.findViewById(R.id.contactEmail);
        emailText.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_SENDTO);
            intent.setData(Uri.parse("mailto:Novera.labs1@gmail.com"));
            intent.putExtra(Intent.EXTRA_SUBJECT, "ملاحظات تطبيق كنوز التاريخ");
            try {
                startActivity(intent);
            } catch (ActivityNotFoundException e) {
                Toast.makeText(requireContext(),
                        "لا يوجد تطبيق بريد إلكتروني مثبت على الجهاز",
                        Toast.LENGTH_SHORT).show();
            }
        });

        return root;
    }
}
