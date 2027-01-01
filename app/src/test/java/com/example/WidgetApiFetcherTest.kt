package com.example

import com.example.data.remote.ApiFetchFailureKind
import com.example.data.remote.WidgetApiFetcher
import com.example.model.WidgetDataSource
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WidgetApiFetcherTest {

  private lateinit var server: MockWebServer
  private lateinit var fetcher: WidgetApiFetcher

  @Before
  fun setUp() {
    server = MockWebServer()
    server.start()
    fetcher = WidgetApiFetcher()
  }

  @After
  fun tearDown() {
    server.shutdown()
  }

  @Test
  fun successExtractsJsonBindings() = runBlocking {
    server.enqueue(MockResponse().setBody("""{"bitcoin":{"usd":65000}}"""))
    val outcome =
      fetcher.fetchDataTimed(
        WidgetDataSource(
          url = server.url("/price").toString(),
          jsonBindings = mapOf("btc" to "bitcoin.usd"),
        )
      )

    assertTrue(outcome.result.isSuccess)
    assertEquals("65,000", outcome.result.getOrThrow()["btc"])
    assertEquals(null, outcome.failureKind)
  }

  @Test
  fun http404IsPermanentWithReadableMessage() = runBlocking {
    server.enqueue(MockResponse().setResponseCode(404).setBody("missing"))
    val outcome = fetcher.fetchDataTimed(WidgetDataSource(url = server.url("/missing").toString()))

    assertTrue(outcome.result.isFailure)
    assertEquals("HTTP 404", outcome.result.exceptionOrNull()?.message)
    assertEquals(ApiFetchFailureKind.PERMANENT, outcome.failureKind)
  }

  @Test
  fun http503IsTransient() = runBlocking {
    server.enqueue(MockResponse().setResponseCode(503).setBody("busy"))
    val outcome = fetcher.fetchDataTimed(WidgetDataSource(url = server.url("/busy").toString()))

    assertTrue(outcome.result.isFailure)
    assertEquals("HTTP 503", outcome.result.exceptionOrNull()?.message)
    assertEquals(ApiFetchFailureKind.TRANSIENT, outcome.failureKind)
    assertTrue(outcome.isTransientFailure)
  }

  @Test
  fun oversizedBodyIsRejected() = runBlocking {
    val huge = "x".repeat(WidgetApiFetcher.MAX_BODY_BYTES + 8)
    server.enqueue(MockResponse().setBody("""{"payload":"$huge"}"""))
    val outcome = fetcher.fetchDataTimed(WidgetDataSource(url = server.url("/huge").toString()))

    assertTrue(outcome.result.isFailure)
    assertEquals("Response too large", outcome.result.exceptionOrNull()?.message)
    assertEquals(ApiFetchFailureKind.PERMANENT, outcome.failureKind)
  }

  @Test
  fun malformedJsonIsRejected() = runBlocking {
    server.enqueue(MockResponse().setBody("{not-json"))
    val outcome = fetcher.fetchDataTimed(WidgetDataSource(url = server.url("/bad").toString()))

    assertTrue(outcome.result.isFailure)
    assertEquals("Malformed JSON response", outcome.result.exceptionOrNull()?.message)
    assertEquals(ApiFetchFailureKind.PERMANENT, outcome.failureKind)
  }

  @Test
  fun emptyAndNonJsonBodiesAreRejected() = runBlocking {
    server.enqueue(MockResponse().setBody(""))
    val empty = fetcher.fetchDataTimed(WidgetDataSource(url = server.url("/empty").toString()))
    assertEquals("Empty response from API", empty.result.exceptionOrNull()?.message)

    server.enqueue(MockResponse().setBody("plain text"))
    val plain = fetcher.fetchDataTimed(WidgetDataSource(url = server.url("/plain").toString()))
    assertEquals("Response is not JSON", plain.result.exceptionOrNull()?.message)
  }
}
