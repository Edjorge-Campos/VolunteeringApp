package com.edjorge.volunteeringapp.ui.common;

import android.text.Editable;
import android.text.TextWatcher;

@FunctionalInterface
public interface SimpleTextWatcher extends TextWatcher {

    void onTextUpdated(CharSequence text);

    @Override
    default void beforeTextChanged(CharSequence s, int start, int count, int after) {
    }

    @Override
    default void onTextChanged(CharSequence s, int start, int before, int count) {
        onTextUpdated(s);
    }

    @Override
    default void afterTextChanged(Editable s) {
    }
}
