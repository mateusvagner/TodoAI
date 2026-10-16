package com.mat.todoai.feature.assistant.data

import ai.koog.agents.core.agent.exception.AIAgentException
import ai.koog.agents.core.agent.exception.AIAgentMaxNumberOfIterationsReachedException
import ai.koog.http.client.KoogHttpClientException
import ai.koog.prompt.executor.clients.LLMClientException
import assertk.assertThat
import assertk.assertions.isEqualTo
import com.mat.todoai.core.domain.DataError
import io.ktor.client.plugins.HttpRequestTimeoutException
import org.junit.Test
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class ErrorMappingTest {

    private fun http(status: Int) = KoogHttpClientException(clientName = "test", statusCode = status)

    @Test
    fun `401 and 403 mean the key was rejected`() {
        assertThat(http(401).toDataError()).isEqualTo(DataError.Network.UNAUTHORIZED)
        assertThat(http(403).toDataError()).isEqualTo(DataError.Network.UNAUTHORIZED)
    }

    @Test
    fun `429 means rate limited`() {
        assertThat(http(429).toDataError()).isEqualTo(DataError.Network.RATE_LIMITED)
    }

    @Test
    fun `5xx means the server failed`() {
        assertThat(http(500).toDataError()).isEqualTo(DataError.Network.SERVER_ERROR)
        assertThat(http(529).toDataError()).isEqualTo(DataError.Network.SERVER_ERROR)
    }

    @Test
    fun `other statuses are unknown network errors`() {
        assertThat(http(418).toDataError()).isEqualTo(DataError.Network.UNKNOWN)
    }

    @Test
    fun `hitting the iteration limit means the agent stopped`() {
        assertThat(AIAgentMaxNumberOfIterationsReachedException(10).toDataError())
            .isEqualTo(DataError.Agent.STEP_LIMIT_REACHED)
    }

    @Test
    fun `no host or refused connection means no internet`() {
        assertThat(UnknownHostException("api").toDataError()).isEqualTo(DataError.Network.NO_INTERNET)
        assertThat(ConnectException("refused").toDataError()).isEqualTo(DataError.Network.NO_INTERNET)
    }

    @Test
    fun `socket and request timeouts mean the request timed out`() {
        assertThat(SocketTimeoutException("slow").toDataError()).isEqualTo(DataError.Network.REQUEST_TIMEOUT)
        assertThat(HttpRequestTimeoutException("https://gateway", 1_000L).toDataError())
            .isEqualTo(DataError.Network.REQUEST_TIMEOUT)
    }

    @Test
    fun `other agent exceptions are agent errors`() {
        assertThat(AIAgentException("something broke").toDataError()).isEqualTo(DataError.Agent.UNKNOWN)
    }

    @Test
    fun `anything else is an unknown network error`() {
        assertThat(IllegalStateException("boom").toDataError()).isEqualTo(DataError.Network.UNKNOWN)
    }

    @Test
    fun `a wrapped cause is found`() {
        val wrapped = RuntimeException("outer", UnknownHostException("api"))
        assertThat(wrapped.toDataError()).isEqualTo(DataError.Network.NO_INTERNET)

        val wrappedHttp = LLMClientException(clientName = "test", cause = http(401))
        assertThat(wrappedHttp.toDataError()).isEqualTo(DataError.Network.UNAUTHORIZED)
    }
}
