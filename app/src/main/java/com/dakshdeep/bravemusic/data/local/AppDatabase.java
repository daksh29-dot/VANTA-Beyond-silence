package com.dakshdeep.bravemusic.data.local;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

@Database(
        entities = {
                TrackEntity.class,
                HistoryEntity.class,
                FavouriteEntity.class,
                PlaylistEntity.class,
                PlaylistEntryEntity.class,
                BookmarkEntity.class,
                BrowserHistoryEntity.class
        },
        version = 2,
        exportSchema = false
)
public abstract class AppDatabase extends RoomDatabase {

    private static volatile AppDatabase instance;

    public static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE tracks ADD COLUMN uri TEXT NOT NULL DEFAULT ''");
            db.execSQL("ALTER TABLE tracks ADD COLUMN artworkUri TEXT NOT NULL DEFAULT ''");
            db.execSQL("ALTER TABLE tracks ADD COLUMN sourceType TEXT NOT NULL DEFAULT 'EXTERNAL'");

            db.execSQL("CREATE TABLE IF NOT EXISTS `playlists` ("
                    + "`playlistId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`name` TEXT NOT NULL, "
                    + "`createdAt` INTEGER NOT NULL, "
                    + "`updatedAt` INTEGER NOT NULL)");

            db.execSQL("CREATE TABLE IF NOT EXISTS `playlist_entries` ("
                    + "`entryId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`playlistId` INTEGER NOT NULL, "
                    + "`trackId` TEXT NOT NULL, "
                    + "`title` TEXT NOT NULL, "
                    + "`artist` TEXT NOT NULL, "
                    + "`album` TEXT NOT NULL, "
                    + "`uri` TEXT NOT NULL, "
                    + "`artworkUri` TEXT NOT NULL, "
                    + "`durationMs` INTEGER NOT NULL, "
                    + "`sourceType` TEXT NOT NULL, "
                    + "`position` INTEGER NOT NULL, "
                    + "`addedAt` INTEGER NOT NULL)");

            db.execSQL("CREATE TABLE IF NOT EXISTS `bookmarks` ("
                    + "`bookmarkId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`url` TEXT NOT NULL, "
                    + "`title` TEXT NOT NULL, "
                    + "`subtitle` TEXT NOT NULL, "
                    + "`category` TEXT NOT NULL, "
                    + "`createdAt` INTEGER NOT NULL)");

            db.execSQL("CREATE TABLE IF NOT EXISTS `browser_history` ("
                    + "`historyId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`url` TEXT NOT NULL, "
                    + "`title` TEXT NOT NULL, "
                    + "`visitedAt` INTEGER NOT NULL)");
        }
    };

    public abstract MusicDao musicDao();

    public static AppDatabase getInstance(Context context) {
        if (instance == null) {
            synchronized (AppDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(
                                    context.getApplicationContext(),
                                    AppDatabase.class,
                                    "bravemusic_local.db"
                            )
                            .addMigrations(MIGRATION_1_2)
                            .build();
                }
            }
        }
        return instance;
    }
}
