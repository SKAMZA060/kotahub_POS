package api;

import org.junit.jupiter.api.Test;

import java.net.URI;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Photos are presigned, so two requests for the same picture carry different signatures.
 *
 * <p>The cache used to be keyed on the whole URL, which meant it never hit: the same product photo
 * was downloaded again on every launch, and nothing that had been fetched before could be reused.
 * Keying on the object makes an unchanged photo a cache hit and a replaced photo a new entry, which
 * is the difference between "the images never load" and "the images refresh".
 */
class ProductImageCacheKeyTest {

    private static final String HOST =
            "https://elasticbeanstalk-eu-north-1-124355652624.s3.eu-north-1.amazonaws.com";

    @Test
    void theSameObjectWithADifferentSignatureSharesOneCacheEntry() {
        URI first = URI.create(HOST + "/shop-images/17/meal-23-1000.png"
                + "?X-Amz-Date=20261106T131337Z&X-Amz-Signature=aaaa");
        URI second = URI.create(HOST + "/shop-images/17/meal-23-1000.png"
                + "?X-Amz-Date=20261106T141337Z&X-Amz-Signature=bbbb");

        assertEquals(ProductImageProvider.cacheKey(first), ProductImageProvider.cacheKey(second),
                "a fresh signature must not invalidate a photo that has not changed");
    }

    @Test
    void aReplacedPhotoGetsItsOwnCacheEntry() {
        URI before = URI.create(HOST + "/shop-images/17/meal-23-1000.png?X-Amz-Signature=aaaa");
        URI after = URI.create(HOST + "/shop-images/17/meal-23-2000.png?X-Amz-Signature=aaaa");

        assertNotEquals(ProductImageProvider.cacheKey(before), ProductImageProvider.cacheKey(after),
                "a new upload must not be served from the old photo's cache entry");
    }

    @Test
    void aDifferentHostIsADifferentEntry() {
        URI bucket = URI.create(HOST + "/shop-images/17/meal-23-1000.png");
        URI cdn = URI.create("https://cdn.example.com/shop-images/17/meal-23-1000.png");

        assertNotEquals(ProductImageProvider.cacheKey(bucket), ProductImageProvider.cacheKey(cdn));
    }

    @Test
    void theKeyIsAStableFileName() {
        URI uri = URI.create(HOST + "/shop-images/17/meal-23-1000.png?X-Amz-Signature=aaaa");
        String key = ProductImageProvider.cacheKey(uri);

        assertEquals(key, ProductImageProvider.cacheKey(uri));
        assertTrue(key.matches("[0-9a-f]{64}"), "expected a hex digest, got: " + key);
    }
}
