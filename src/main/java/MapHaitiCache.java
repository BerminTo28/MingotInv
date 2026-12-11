import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

public final class MapHaitiCache {
    private static final Logger LOGGER = Logger.getLogger(MapHaitiCache.class.getName());
    
    private static final ConcurrentHashMap<String, CachedData> cache = new ConcurrentHashMap<>();
    private static final long TTL_MS = 5 * 60 * 1000; // 5 minutes

    public static class CachedData {
        public final MapHaitiDataModel dataModel;
        public final long timestamp;

        public CachedData(MapHaitiDataModel dataModel) {
            this.dataModel = dataModel;
            this.timestamp = System.currentTimeMillis();
        }

        public boolean isExpired() {
            return (System.currentTimeMillis() - timestamp) > TTL_MS;
        }
    }

    // Retrait du paramètre Connection car loadData() ne l'attend pas
    public static MapHaitiDataModel getOrLoad(String userEmail) throws Exception {
        CachedData cached = cache.get(userEmail);
        if (cached != null && !cached.isExpired()) {
            LOGGER.info("[MapHaitiCache] Utilisation du cache mémoire pour " + userEmail);
            return cached.dataModel;
        }

        LOGGER.info("[MapHaitiCache] Chargement initial des données de la carte pour " + userEmail);
        InvestissementData dao = new InvestissementData();
        MapHaitiDataModel dataModel = new MapHaitiDataModel(dao);
        dataModel.loadData(); // Appel sans argument conforme à votre implémentation

        cache.put(userEmail, new CachedData(dataModel));
        return dataModel;
    }

    public static void invalidate(String userEmail) {
        if (userEmail != null) {
            cache.remove(userEmail);
        } else {
            cache.clear();
        }
    }
}