package com.cleanframe.philips;
import org.junit.Test;
import static org.junit.Assert.*;
public class AerialSourcesTest {
 @Test public void restrictsMediaToAppleHttps() {
  assertTrue(AerialSources.apple("https://sylvan.apple.com/Aerials/video.mov"));
  for(String value:new String[]{"http://sylvan.apple.com/v.mov","https://sylvan.apple.com.evil.example/v.mov","https://user@sylvan.apple.com/v.mov","https://sylvan.apple.com:444/v.mov","file:///etc/passwd","https://127.0.0.1/v.mov"}) assertFalse(value,AerialSources.apple(value));
 }
}
