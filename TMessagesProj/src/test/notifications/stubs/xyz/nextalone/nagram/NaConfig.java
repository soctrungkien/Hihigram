package xyz.nextalone.nagram;
public class NaConfig {
    public static final NaConfig INSTANCE=new NaConfig();
    private final Bool rules=new Bool(),keywords=new Bool(),reactions=new Bool();
    public Bool getNotificationRules(){return rules;} public Bool getKeywordReminders(){return keywords;} public Bool getHideReactionNotifications(){return reactions;}
    public static class Bool { private boolean v; public boolean Bool(){return v;} public void setConfigBool(boolean x){v=x;} }
}
