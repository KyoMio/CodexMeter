package com.kmnexus.codexmeter.refresh

import com.kmnexus.codexmeter.domain.quota.CurrentQuotaState
import kotlinx.coroutines.CancellationException

class CompositeCurrentQuotaStatePublisher(
    private val publishers: List<CurrentQuotaStatePublisher>,
) : CurrentQuotaStatePublisher, PerAccountQuotaEffectPublisher {
    internal val members: List<CurrentQuotaStatePublisher>
        get() = publishers

    override suspend fun publish(state: CurrentQuotaState) {
        publishers.forEach { publisher ->
            try {
                publisher.publish(state)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
            }
        }
    }

    override suspend fun publishAccountEffects(state: CurrentQuotaState) {
        publishers.forEach { publisher ->
            if (publisher !is PerAccountQuotaEffectPublisher) return@forEach
            try {
                publisher.publishAccountEffects(state)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
            }
        }
    }
}
