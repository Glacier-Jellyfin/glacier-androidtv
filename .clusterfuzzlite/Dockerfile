# ClusterFuzzLite image for the :fuzz module: JDK and Jazzer, no Android SDK.
# Pinned by digest so the build only changes with a reviewed update.
FROM gcr.io/oss-fuzz-base/base-builder-jvm:v1@sha256:d12a3d79b85cb6b75c728cb2af79ff8da963ed31155ce87771751b1caea3961c
COPY . $SRC/glacier
WORKDIR $SRC/glacier
COPY .clusterfuzzlite/build.sh $SRC/
