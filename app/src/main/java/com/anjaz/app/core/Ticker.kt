package com.anjaz.app.core

import com.anjaz.app.data.Clock
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** الوقت الحالي كل دقيقة: «متأخرة» و«اليوم» يتغيّران والشاشة مفتوحة. */
fun minutes(clock: Clock): Flow<Long> = flow {
    while (true) {
        emit(clock.now())
        delay(60_000)
    }
}
