package com.edjorge.volunteeringapp.repository;

import com.edjorge.volunteeringapp.model.TestDataSummary;

public interface TestDataRepository {

    void createDemoData(String ownerUid, ResultCallback<TestDataSummary> callback);

    void getDemoDataSummary(String ownerUid, ResultCallback<TestDataSummary> callback);

    void resetDemoData(String ownerUid, ResultCallback<Integer> callback);
}
