package com.example.umdisasteralert.data.local;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "reports")
public final class ReportEntity {
    @PrimaryKey @NonNull public final String id;
    @NonNull public final String category;
    @NonNull public final String location;
    @NonNull public final String description;
    @Nullable public final byte[] photo;
    @NonNull public final String status;
    public final long createdAt;
    @Nullable public final Long reviewedAt;

    public ReportEntity(@NonNull String id, @NonNull String category, @NonNull String location,
                        @NonNull String description, @Nullable byte[] photo, @NonNull String status,
                        long createdAt, @Nullable Long reviewedAt) {
        this.id = id;
        this.category = category;
        this.location = location;
        this.description = description;
        this.photo = photo;
        this.status = status;
        this.createdAt = createdAt;
        this.reviewedAt = reviewedAt;
    }
}
