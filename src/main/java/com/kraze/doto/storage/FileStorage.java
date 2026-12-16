package com.kraze.doto.storage;

import org.springframework.core.io.Resource;

import java.io.InputStream;

//Where uploaded files live, the rest of application only talks to this interface
//Local disk implementation will be later be replaced
//Files are addressed by an opaque {@code key} that the server generates (a UUID). Keys never come from user input.
public interface FileStorage {

    //writes the stream under the key
    void store(String key, InputStream content);

    //returns the stored file
    //throws ResourceNotFoundException
    Resource load(String key);

    //remove the file if it exists
    void delete(String key);
}
