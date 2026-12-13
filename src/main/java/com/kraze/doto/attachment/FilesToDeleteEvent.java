package com.kraze.doto.attachment;

import java.util.List;

//Stored files that are no longer needed
public record FilesToDeleteEvent (List<String> storageKeys){}
