package io.github.sob1234509876.osa.client.api;

// The repository property SPI, in the post-rename convention (api package, mirroring
// OsftpLibraryProperty): consumers override any bean of this type to point the client at
// their server, the defaults live in OsaLibraryPropertyComponent.

/**
 * The repository property SPI, in the post-rename {@code api} convention (mirroring
 * {@code OsftpLibraryProperty}): consumers override any bean of this type to point the
 * client at their server; the defaults live in
 * {@code OsaLibraryPropertyComponent}.
 */
public interface OsaLibraryProperty {

    /**
     * @return absolute base of every request URL, e.g. {@code http://localhost:8080};
     * never blank
     */
    String getBaseUri();

    /**
     * @return connect and read timeout for the HTTP stack, in milliseconds
     */
    int getTimeout();
}
