package com.example.umdisasteralert.data.local;

import androidx.annotation.Nullable;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface ReportDao {
    // Retrying a save after recreation uses the same report ID.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insert(ReportEntity report);

    @Query("SELECT id, category, location, status, createdAt FROM reports "
            + "ORDER BY createdAt DESC, id")
    List<ReportSummary> listReports();

    @Nullable
    @Query("SELECT * FROM reports WHERE id = :id")
    ReportEntity findReport(String id);

    // A second decision from an older dialog cannot overwrite the first one.
    @Query("UPDATE reports SET status = :nextStatus, reviewedAt = :reviewedAt "
            + "WHERE id = :id AND status = :expectedStatus")
    int updateStatus(String id, String expectedStatus, String nextStatus, long reviewedAt);
}
