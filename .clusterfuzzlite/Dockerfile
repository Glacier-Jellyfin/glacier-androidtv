# ClusterFuzzLite image for the :fuzz module: JDK and Jazzer, no Android SDK.
# Pinned by digest so the build only changes with a reviewed update.
FROM gcr.io/oss-fuzz-base/base-builder-jvm:v1@sha256:c4e992e3b37e9005978adae45e92a3713e64003ad635e2ca24e1931face7ee6f
COPY . $SRC/glacier
WORKDIR $SRC/glacier
COPY .clusterfuzzlite/build.sh $SRC/
