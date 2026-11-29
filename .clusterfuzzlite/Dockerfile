# ClusterFuzzLite image for the :fuzz module: JDK and Jazzer, no Android SDK.
# Pinned by digest so the build only changes with a reviewed update.
FROM gcr.io/oss-fuzz-base/base-builder-jvm:v1@sha256:d72ff07bbaee712c847058889209a2f7abdb9caf5c10ceafedf8f61eda94abcc
COPY . $SRC/glacier
WORKDIR $SRC/glacier
COPY .clusterfuzzlite/build.sh $SRC/
