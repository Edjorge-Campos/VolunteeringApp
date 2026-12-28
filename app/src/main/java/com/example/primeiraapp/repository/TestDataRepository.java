package com.example.primeiraapp.repository;

import com.example.primeiraapp.model.TestDataSummary;

public interface TestDataRepository {

    void createDemoData(String ownerUid, ResultCallback<TestDataSummary> callback);

    void getDemoDataSummary(String ownerUid, ResultCallback<TestDataSummary> callback);

    void resetDemoData(String ownerUid, ResultCallback<Integer> callback);
}
