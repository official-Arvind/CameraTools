buildscript {
    configurations.classpath {
        resolutionStrategy.force("com.google.guava:guava:33.8.0-jre")
    }
}

plugins {
    id("com.android.application") version "9.5.3" apply false
}
