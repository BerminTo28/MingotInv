import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class AppSession {

    private final String id;
    private long creationTime;
    private long lastAccessTime;
    private String ipAddress;
    private String userAgent;
    private volatile boolean invalidated;
    private final Map<String, Object> attributes = new ConcurrentHashMap<>();

    public AppSession(String id) {
        this.id = id;
    }

    public String getId() { return id; }

    public long getCreationTime()              { return creationTime; }
    public void setCreationTime(long t)        { this.creationTime = t; }

    public long getLastAccessTime()            { return lastAccessTime; }
    public void setLastAccessTime(long t)      { this.lastAccessTime = t; }
    public void touch()                        { this.lastAccessTime = System.currentTimeMillis(); }

    public String getIpAddress()               { return ipAddress; }
    public void   setIpAddress(String ip)      { this.ipAddress = ip; }

    public String getUserAgent()               { return userAgent; }
    public void   setUserAgent(String ua)      { this.userAgent = ua; }

    public boolean isInvalidated()             { return invalidated; }

    public void invalidate() {
        this.invalidated = true;
        this.attributes.clear();
    }

    public Object getAttribute(String name) {
        return attributes.get(name);
    }

    public void setAttribute(String name, Object value) {
        if (invalidated) throw new IllegalStateException("Session invalidée");
        if (value == null) attributes.remove(name);
        else attributes.put(name, value);
    }

    public void removeAttribute(String name) {
        attributes.remove(name);
    }

    public Map<String, Object> getAttributes() {
        return Collections.unmodifiableMap(attributes);
    }

    public boolean isSameClient(String ip, String ua) {
        boolean sameIp = (ip == null) || (ipAddress == null) || ip.equals(ipAddress);
        boolean sameUa = (ua == null) || (userAgent == null) || ua.equals(userAgent);
        return sameIp && sameUa;
    }
}