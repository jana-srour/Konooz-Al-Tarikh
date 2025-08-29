package com.example.kesas_tarikh.ui.prophet;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

public class ProphetStoriesViewModel extends ViewModel {

    private final MutableLiveData<String> mText;

    public ProphetStoriesViewModel() {
        mText = new MutableLiveData<>();
        mText.setValue("This is prophets stories fragment");
    }

    public LiveData<String> getText() {
        return mText;
    }
}