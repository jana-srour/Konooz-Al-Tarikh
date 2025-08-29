package com.example.kesas_tarikh.ui.olama;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

public class OlamaStoriesViewModel extends ViewModel {

    private final MutableLiveData<String> mText;

    public OlamaStoriesViewModel() {
        mText = new MutableLiveData<>();
        mText.setValue("This is olama fragment");
    }

    public LiveData<String> getText() {
        return mText;
    }
}