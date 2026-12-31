package com.instantaxtion.hunters;

import android.app.job.JobParameters;
import android.app.job.JobService;

public final class UpdateJob extends JobService {
    volatile boolean stopped;

    @Override public boolean onStartJob(JobParameters params) {
        stopped = false;
        Library library = Library.get(this);
        library.io.execute(() -> {
            try { library.sync(this); }
            finally { if (!stopped) jobFinished(params, false); }
        });
        return true;
    }

    @Override public boolean onStopJob(JobParameters params) {
        stopped = true;
        return true;
    }
}
