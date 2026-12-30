package java.lang.invoke;

import java.util.AbstractMap;
import java.util.AbstractSet;
import java.util.Iterator;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A concurrent map made of 16 small ones. Java's startup cache can't hold an array over 256 KB, which is what one map
 * grows to with every method type of a server in it.
 */
final class ShardedMap<K, V> extends AbstractMap<K, V> {

    private final ConcurrentHashMap<K, V>[] shards;

    @SuppressWarnings({"unchecked", "rawtypes"})
    ShardedMap() {
        shards = new ConcurrentHashMap[16];
        for (int i = 0; i < shards.length; i++) {
            shards[i] = new ConcurrentHashMap<>(64);
        }
    }

    // The top bits after spreading, since each shard picks its slots by the low ones
    private ConcurrentHashMap<K, V> shard(Object key) {
        return shards[(key.hashCode() * 0x9E3779B9) >>> 28];
    }

    @Override
    public V get(Object key) {
        return shard(key).get(key);
    }

    @Override
    public boolean containsKey(Object key) {
        return shard(key).containsKey(key);
    }

    @Override
    public V put(K key, V value) {
        return shard(key).put(key, value);
    }

    @Override
    public V putIfAbsent(K key, V value) {
        return shard(key).putIfAbsent(key, value);
    }

    @Override
    public V replace(K key, V value) {
        return shard(key).replace(key, value);
    }

    @Override
    public boolean replace(K key, V oldValue, V newValue) {
        return shard(key).replace(key, oldValue, newValue);
    }

    @Override
    public V remove(Object key) {
        return shard(key).remove(key);
    }

    @Override
    public boolean remove(Object key, Object value) {
        return shard(key).remove(key, value);
    }

    @Override
    public void clear() {
        for (ConcurrentHashMap<K, V> shard : shards) {
            shard.clear();
        }
    }

    @Override
    public int size() {
        int size = 0;
        for (ConcurrentHashMap<K, V> shard : shards) {
            size += shard.size();
        }
        return size;
    }

    @Override
    public Set<Map.Entry<K, V>> entrySet() {
        return new Entries();
    }

    private final class Entries extends AbstractSet<Map.Entry<K, V>> {

        @Override
        public int size() {
            return ShardedMap.this.size();
        }

        @Override
        public Iterator<Map.Entry<K, V>> iterator() {
            return new EntryIterator();
        }
    }

    private final class EntryIterator implements Iterator<Map.Entry<K, V>> {

        private int nextShard = 1;
        private Iterator<Map.Entry<K, V>> entries = shards[0].entrySet().iterator();

        @Override
        public boolean hasNext() {
            while (!entries.hasNext()) {
                if (nextShard == shards.length) {
                    return false;
                }
                entries = shards[nextShard++].entrySet().iterator();
            }
            return true;
        }

        @Override
        public Map.Entry<K, V> next() {
            if (!hasNext()) {
                throw new NoSuchElementException();
            }
            return entries.next();
        }

        @Override
        public void remove() {
            entries.remove();
        }
    }
}
