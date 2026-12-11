import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;


public class HttpSession {

    private volatile String id;
    private final Map<String, Object> attributes = new ConcurrentHashMap<>();
    private final AtomicLong creationTime = new AtomicLong(0L);
    private final AtomicLong lastAccessTime = new AtomicLong(0L);
    private volatile String ipAddress;
    private volatile String userAgent;
    private volatile boolean invalidated = false;

    public HttpSession(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("HttpSession : id obligatoire");
        }
        this.id = id;
        long now = System.currentTimeMillis();
        this.creationTime.set(now);
        this.lastAccessTime.set(now);
    }


    @Deprecated
    public HttpSession() {
        this.id = null;
    }

    public String getId() {
        return id;
    }

    void setId(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("HttpSession : id obligatoire");
        }
        this.id = id;
    }

    public void setAttribute(String name, Object value) {
        if (name == null || name.isBlank()) return;
        if (invalidated) {
  return;
        }
        if (value == null) {
            attributes.remove(name);
        } else {
            attributes.put(name, value);
        }
    }

    public Object getAttribute(String name) {
        if (name == null || invalidated) return null;
        return attributes.get(name);
    }

    public void removeAttribute(String name) {
        if (name == null || invalidated) return;
        attributes.remove(name);
    }

    public Map<String, Object> getAttributes() {
        if (invalidated) return Collections.emptyMap();
        return Collections.unmodifiableMap(new ConcurrentHashMap<>(attributes));
    }

    public void clearAttributes() {
        if (invalidated) return;
        attributes.clear();
    }

    public int getAttributeCount() {
        return attributes.size();
    }
    public long getCreationTime() {
        return creationTime.get();
    }

    public void setCreationTime(long t) {
        if (t > 0) creationTime.set(t);
    }

    public long getLastAccessTime() {
        return lastAccessTime.get();
    }

    public void setLastAccessTime(long t) {
        if (t > 0) lastAccessTime.set(t);
    }


    public long touch() {
        long now = System.currentTimeMillis();
        lastAccessTime.set(now);
        return now;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public void setIpAddress(String ipAddress) {
        this.ipAddress = (ipAddress != null && !ipAddress.isBlank())
                ? ipAddress.trim() : null;
    }

    public String getUserAgent() {
        return userAgent;
    }

    public void setUserAgent(String userAgent) {
        this.userAgent = (userAgent != null && !userAgent.isBlank())
                ? truncate(userAgent, 512) : null;
    }

    public boolean isSameClient(String reqIp, String reqUserAgent) {
        boolean aUaStocke = (userAgent != null && !userAgent.isBlank());
        boolean aIpStockee = (ipAddress != null && !ipAddress.isBlank());
        if (!aUaStocke && !aIpStockee) return true;
        if (aUaStocke && reqUserAgent != null && !reqUserAgent.isBlank()) {
            if (!userAgent.equals(reqUserAgent)) return false;
        }
        if (aIpStockee && reqIp != null && !reqIp.isBlank()) {
            if (!ipAddress.equals(reqIp)) return false;
        }

        return true;
    }

    public boolean isInvalidated() {
        return invalidated;
    }

    public void invalidate() {
        if (invalidated) return;
        invalidated = true;
        attributes.clear();
    }
    private static String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }

    @Override
    public String toString() {
        String maskedId = "null";
        if (id != null && !id.isBlank()) {
            maskedId = id.substring(0, Math.min(6, id.length())) + "...";
        }
        return "HttpSession{" +
                "id='" + maskedId + '\'' +
                ", attributeCount=" + attributes.size() +
                ", createdAt=" + creationTime.get() +
                ", lastAccess=" + lastAccessTime.get() +
                ", invalidated=" + invalidated +
                '}';
    }
}