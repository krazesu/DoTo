package com.kraze.doto.storage;

import com.kraze.doto.common.exception.ResourceNotFoundException;
import com.kraze.doto.common.exception.StorageException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/*
    Temporarily store files in a folder on the server's disk.
 */

@Slf4j
@Component
public class LocalFileStorage implements FileStorage{
    private final Path root;

    public LocalFileStorage(@Value("${app.storage.path:./uploads}") String path){
        this.root = Path.of(path).toAbsolutePath().normalize();
        try{
            Files.createDirectories(root);
        }
        catch (IOException e){
            throw new StorageException("Cannot create the storage folder" + root, e);
        }
    }

    @Override
    public void store(String key, InputStream content) {
        try{
            Files.copy(content, resolve(key), StandardCopyOption.REPLACE_EXISTING);
        }
        catch (IOException e){
            throw new StorageException("Could not write the file", e);
        }
    }

    @Override
    public void delete(String key) {
        try{
            Files.deleteIfExists(resolve(key));
        }
        catch (IOException | StorageException e){
            log.warn("Could not delete stored file {}: {}", key, e.toString());
        }
    }

    @Override
    public Resource load(String key) {
        Path file = resolve(key);
        if(!Files.isReadable(file)){
            throw new ResourceNotFoundException("File not Found");
        }
        return new FileSystemResource(file);
    }

    //Helper Functions

    //turn the server generated key into a path inside the storage folder
    private Path resolve(String key){
        Path file = root.resolve(key).normalize();
        if(!file.startsWith(root) || file.equals(root)){
            throw new StorageException("Invalid storage key: " + key);
        }
        return file;
    }
}
