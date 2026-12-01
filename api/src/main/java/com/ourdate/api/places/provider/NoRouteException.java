package com.ourdate.api.places.provider;

/** The provider answered, but there is no route between the points in this mode. */
public class NoRouteException extends RuntimeException {

	public NoRouteException(String message) {
		super(message);
	}

}
