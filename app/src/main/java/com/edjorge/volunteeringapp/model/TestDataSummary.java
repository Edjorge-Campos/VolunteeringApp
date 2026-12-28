package com.edjorge.volunteeringapp.model;

import java.util.Collections;
import java.util.List;
import java.util.Map;

public final class TestDataSummary {

    private final int userCount;
    private final int birthdayCount;
    private final int signupCount;
    private final List<String> sampleUserNames;
    private final Map<String, Integer> signupsByShift;

    public TestDataSummary(
            int userCount,
            int birthdayCount,
            int signupCount,
            List<String> sampleUserNames,
            Map<String, Integer> signupsByShift
    ) {
        this.userCount = userCount;
        this.birthdayCount = birthdayCount;
        this.signupCount = signupCount;
        this.sampleUserNames = Collections.unmodifiableList(sampleUserNames);
        this.signupsByShift = Collections.unmodifiableMap(signupsByShift);
    }

    public int getUserCount() {
        return userCount;
    }

    public int getBirthdayCount() {
        return birthdayCount;
    }

    public int getSignupCount() {
        return signupCount;
    }

    public List<String> getSampleUserNames() {
        return sampleUserNames;
    }

    public Map<String, Integer> getSignupsByShift() {
        return signupsByShift;
    }
}
