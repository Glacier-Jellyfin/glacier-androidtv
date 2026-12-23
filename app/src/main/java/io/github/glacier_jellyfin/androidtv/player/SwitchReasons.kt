package io.github.glacier_jellyfin.androidtv.player

import io.github.glacier_jellyfin.androidtv.ui.info.SwitchCause
import io.github.glacier_jellyfin.androidtv.ui.info.SwitchReason

/** The reason of a step to another stream; no trigger is the way back, which the recovered link allows. */
internal fun switchReason(
    trigger: HandoverTrigger?,
    linkBps: Int? = null,
    needBps: Int? = null,
) = SwitchReason(
    when (trigger) {
        HandoverTrigger.Link -> SwitchCause.LinkSlow
        HandoverTrigger.Draining -> SwitchCause.Draining
        HandoverTrigger.Stalls -> SwitchCause.Stalls
        HandoverTrigger.Throughput -> SwitchCause.Throughput
        null -> SwitchCause.LinkRecovered
    },
    linkBps,
    needBps,
)
