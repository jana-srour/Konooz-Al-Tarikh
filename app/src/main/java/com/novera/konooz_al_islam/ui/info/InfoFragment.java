package com.novera.konooz_al_islam.ui.info;

import android.os.Bundle;
import android.text.Html;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.novera.konooz_al_islam.R;
import com.novera.konooz_al_islam.databinding.FragmentInfoBinding;
import com.novera.konooz_al_islam.ui.database.StoryRepository;

public class InfoFragment extends Fragment {

    private FragmentInfoBinding binding;

    public View onCreateView(@NonNull LayoutInflater inflater,
                             ViewGroup container, Bundle savedInstanceState) {

        binding = FragmentInfoBinding.inflate(inflater, container, false);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            String email = !TextUtils.isEmpty(user.getEmail())
                    ? user.getEmail()
                    : StoryRepository.getSavedSignedInEmail(requireContext());
            if (!TextUtils.isEmpty(email)) {
                binding.accountStatusText.setText(getString(R.string.account_signed_in_format, email));
            } else {
                binding.accountStatusText.setText("تم تسجيل الدخول بحساب Google");
            }
        } else {
            binding.accountStatusText.setText(getString(R.string.account_guest_label));
        }

        binding.infoText.setText(Html.fromHtml(
                        "يُهدى ثواب هذا العمل الى المعصومين الأربعة عشر والى أرواح جميع الشهداء الذين هدونا بدمائهم لهذا الطريق وأوصونا بالتعرف على ديننا جيدا ولاسيما الأصدقاء: <br>" +
                                "&#10024; الشهيد المجاهد علي محمد الرّز <br>" +
                                "&#10024; الشهيد المجاهد قاسم محمد الرّز <br>" +
                                "&#10024; الشهيد المجاهد حسين موسى ابراهيم <br>" +
                                "&#10024; الشهيد المجاهد علي الرضا فادي ناصر <br>" +
                                "&#10024; الشهيد المجاهد حسن غازي الشرتوني <br>" +
                                "&#10024; الشهيد المجاهد حسن ناصر الدقماق <br>" +
                                "&#10024; الشهيد المجاهد أحمد ناصر الدقماق <br>" +
                                "&#10024; الشهيد المجاهد موسى يوسف سلمان <br>" +
                                "&#10024; الشهيد المجاهد حيدر يحي الدر <br>" +
                                "&#10024; الشهيد المجاهد علي غضبون <br>" +
                                "&#10024; وخصوصاً الشهيد الأقدس السيد حسن نصرالله..<br><br>" +
                                "هذا التطبيق يشمل على قصص وتعريف بالأنبياء والأئمة عليهم السلام، بالإضافة إلى الصحابة والعلماء والتاريخ... على حسب الروايات والإعتقادات الشيعية.<br><br>" +
                        "نعمل على تحديثات جديدة لهذا التطبيق والذي سوف يضم ان شاء الله تعالى:<br><br>" +
                        "&#128204; المزيد من الشخصيات بمختلف الأبواب حتى نتمكن من جعل التطبيق يحتوي على الكثير فيكون مرجع سريع للبعض.<br>" +
                        "&#128204; شخصيات أعداء الإسلام والأنبياء وقصصهم معهم ومع الأئمة<br>" +
                "&#128204; قصص القرآن الكريم (قصص النساء والحيوان والانسان ومتفرقات)<br>" +
                        "&#128204; التاريخ الاسلامي الكامل<br>" +
                        "&#128204; الديانات والمذاهب الإسلامية وشخصياتهم",
                        Html.FROM_HTML_MODE_LEGACY
        ));

        return binding.getRoot();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
