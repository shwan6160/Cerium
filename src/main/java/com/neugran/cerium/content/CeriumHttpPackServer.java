package com.neugran.cerium.content;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

public final class CeriumHttpPackServer {
	public static final String PACK_PATH = "/cerium-pack.zip";
	private static final Logger LOGGER = LoggerFactory.getLogger("Cerium");

	private HttpServer server;
	private volatile CeriumPackGenerator.BuiltResourcePack currentPack;

	public synchronized void startOrUpdate(String bindHost, int port, CeriumPackGenerator.BuiltResourcePack pack) {
		this.currentPack = pack;
		if (pack == null) {
			stop();
			return;
		}
		if (this.server != null) {
			return;
		}
		try {
			HttpServer httpServer = HttpServer.create(new InetSocketAddress(bindHost, port), 0);
			httpServer.createContext(PACK_PATH, this::handleRequest);
			httpServer.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
			httpServer.start();
			this.server = httpServer;
			LOGGER.info(
				"Cerium embedded resource pack HTTP server started at http://{}:{}{}",
				bindHost,
				httpServer.getAddress().getPort(),
				PACK_PATH
			);
		} catch (IOException e) {
			LOGGER.error("Failed to start Cerium embedded HTTP server on {}:{}", bindHost, port, e);
		}
	}

	public synchronized int getBoundPort() {
		return this.server == null ? -1 : this.server.getAddress().getPort();
	}

	public synchronized void stop() {
		if (this.server != null) {
			this.server.stop(0);
			this.server = null;
			LOGGER.info("Cerium embedded resource pack HTTP server stopped.");
		}
		this.currentPack = null;
	}

	private void handleRequest(HttpExchange exchange) throws IOException {
		try {
			String method = exchange.getRequestMethod();
			if (!"GET".equalsIgnoreCase(method) && !"HEAD".equalsIgnoreCase(method)) {
				exchange.sendResponseHeaders(405, -1);
				return;
			}
			CeriumPackGenerator.BuiltResourcePack pack = this.currentPack;
			if (pack == null) {
				exchange.sendResponseHeaders(404, -1);
				return;
			}

			byte[] data = pack.bytes();
			exchange.getResponseHeaders().set("Content-Type", "application/zip");
			exchange.getResponseHeaders().set("ETag", "\"" + pack.sha1Hex() + "\"");
			exchange.getResponseHeaders().set("Cache-Control", "no-cache");

			if ("HEAD".equalsIgnoreCase(method)) {
				exchange.sendResponseHeaders(200, -1);
				return;
			}

			exchange.sendResponseHeaders(200, data.length);
			try (OutputStream out = exchange.getResponseBody()) {
				out.write(data);
			}
		} finally {
			exchange.close();
		}
	}
}
