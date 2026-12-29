package com.example.umdisasteralert.data.local;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

@Database(entities = {ReportEntity.class}, version = 1, exportSchema = true)
public abstract class ReportDatabase extends RoomDatabase {
    public static final String FILE_NAME = "local_reports.db";
    private static ReportDatabase instance;

    public abstract ReportDao reports();

    public static synchronized ReportDatabase getInstance(Context context) {
        if (instance == null) {
            instance = Room.databaseBuilder(
                    context.getApplicationContext(), ReportDatabase.class, FILE_NAME
            ).build();
        }
        return instance;
    }
}
