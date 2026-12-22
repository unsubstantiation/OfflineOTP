package com.fairuniversal.offlineotp;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;

/**
 * Installed only with the instrumentation APK. Never accesses the target application's vault.
 *
 * <p>Java on purpose: this provider runs in the test APK's own process, where Kotlin's standard
 * library is absent because the build leaves it to the application APK.
 */
public final class BackupProbeProvider extends ContentProvider {
    private boolean denyRead;
    private boolean corruptRead;
    private int reads;
    private int writes;

    private File root() {
        File root = new File(getContext().getCacheDir(), "backup-provider-probes");
        root.mkdirs();
        return root;
    }

    private File file(Uri uri) throws FileNotFoundException {
        String name = uri.getLastPathSegment();
        if (name == null || !name.matches("probe-[a-z0-9-]+")) throw new FileNotFoundException();
        return new File(root(), name);
    }

    /** For the operations that cannot report a missing file. */
    private File requireFile(Uri uri) {
        try {
            return file(uri);
        } catch (FileNotFoundException error) {
            throw new IllegalArgumentException("Unknown probe document");
        }
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public synchronized Bundle call(String method, String arg, Bundle extras) {
        switch (method) {
            case "reset":
                // The directory only ever holds flat probe files.
                File[] files = root().listFiles();
                if (files != null) {
                    for (File file : files) file.delete();
                }
                denyRead = false;
                corruptRead = false;
                reads = 0;
                writes = 0;
                break;
            case "deny-read":
                denyRead = true;
                break;
            case "corrupt-read":
                corruptRead = true;
                break;
            case "stats":
                break;
            default:
                throw new IllegalArgumentException("Unknown probe command");
        }
        Bundle stats = new Bundle();
        stats.putInt("reads", reads);
        stats.putInt("writes", writes);
        return stats;
    }

    @Override
    public synchronized ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File target = file(uri);
        if (mode.contains("w")) {
            writes++;
            return ParcelFileDescriptor.open(target, ParcelFileDescriptor.parseMode(mode));
        }
        reads++;
        if (denyRead) throw new FileNotFoundException("Probe read denied");
        if (corruptRead) {
            File corrupt = new File(root(), "corrupt");
            try (FileOutputStream stream = new FileOutputStream(corrupt)) {
                stream.write(0);
            } catch (IOException error) {
                throw new FileNotFoundException("Probe could not prepare the corrupt document");
            }
            return ParcelFileDescriptor.open(corrupt, ParcelFileDescriptor.parseMode("r"));
        }
        return ParcelFileDescriptor.open(target, ParcelFileDescriptor.parseMode("r"));
    }

    @Override
    public String getType(Uri uri) {
        return "application/octet-stream";
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        String[] columns = projection != null
                ? projection
                : new String[] {OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        Object[] row = new Object[columns.length];
        for (int index = 0; index < columns.length; index++) {
            if (OpenableColumns.DISPLAY_NAME.equals(columns[index])) {
                row[index] = requireFile(uri).getName();
            } else if (OpenableColumns.SIZE.equals(columns[index])) {
                row[index] = requireFile(uri).length();
            }
        }
        MatrixCursor cursor = new MatrixCursor(columns);
        cursor.addRow(row);
        return cursor;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return requireFile(uri).delete() ? 1 : 0;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException();
    }
}
