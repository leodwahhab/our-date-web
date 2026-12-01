package com.ourdate.api.places.provider.osm;

import java.net.http.HttpClient;

import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** HTTP setup shared by the OSM providers. */
final class OsmHttp {

	private OsmHttp() {
	}

	/** A builder with timeouts, for production. */
	static RestClient.Builder builder(OsmProperties properties) {
		JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
				HttpClient.newBuilder().connectTimeout(properties.timeout()).build());
		factory.setReadTimeout(properties.timeout());
		return RestClient.builder().requestFactory(factory);
	}

	/** Adds what every request carries (the User-Agent the services ask for). */
	static RestClient.Builder identify(RestClient.Builder builder, OsmProperties properties) {
		return builder.defaultHeader(HttpHeaders.USER_AGENT, properties.userAgent());
	}

}
