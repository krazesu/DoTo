package com.kraze.doto.realtime;

import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Topics {
    private Topics(){}

    public static final String MEMBERSHIP_QUEUE = "/user/queue/membership";

    public static final String MEMBERSHIP_QUEUE_SERVER = "/queue/membership";

    private static final Pattern WORKSPACE_TOPIC =
            Pattern.compile("^/topic/workspaces/(\\d+)/(tasks|progress|workspace)$");

    public static String tasks(Long workspaceId){
        return "/topic/workspaces/"+workspaceId+"/tasks";
    }

    public static String progress(Long workspaceId){
        return "/topic/workspaces/"+workspaceId+"/progress";
    }

    public static String workspaces(Long workspaceId){
        return "/topic/workspaces/"+workspaceId + "/workspace";
    }

    public static String collaboration(Long workspaceId){
        return "/topic/workspaces/"+workspaceId+"/collaboration";
    }

    public static OptionalLong workspaceIdOf(String destination){
        if(destination == null){
            return OptionalLong.empty();
        }

        Matcher matcher =  WORKSPACE_TOPIC.matcher(destination);
        if(!matcher.matches()){
            return OptionalLong.empty();
        }
        try {
            return OptionalLong.of(Long.parseLong(matcher.group(1)));
        } catch (NumberFormatException tooLarge) {
            return OptionalLong.empty();
        }
    }
}
