package com.example.umdisasteralert.data.local;

import androidx.annotation.NonNull;

/** The list query projects only text and timestamps, so opening it does not read photo blobs. */
public final class ReportSummary {
    @NonNull public final String id;
    @NonNull public final String category;
    @NonNull public final String location;
    @NonNull public final String status;
    public final long createdAt;

    public ReportSummary(@NonNull String id, @NonNull String category, @NonNull String location,
                         @NonNull String status, long createdAt) {
        this.id = id;
        this.category = category;
        this.location = location;
        this.status = status;
        this.createdAt = createdAt;
    }
}
