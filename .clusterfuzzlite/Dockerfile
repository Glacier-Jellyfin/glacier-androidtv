# ClusterFuzzLite image for the :fuzz module: JDK and Jazzer, no Android SDK.
# Pinned by digest so the build only changes with a reviewed update.
FROM gcr.io/oss-fuzz-base/base-builder-jvm:v1@sha256:568624fe11e9e43f73adb2a3dc009e704949540596cf5d0a54f2533ae0efbe09
COPY . $SRC/glacier
WORKDIR $SRC/glacier
COPY .clusterfuzzlite/build.sh $SRC/
