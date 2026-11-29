use jni::objects::JClass;
use jni::sys::{jboolean, jfloat};
use jni::JNIEnv;
use std::f32::consts::FRAC_PI_2;

fn equal_power_gain(progress: f32, fade_in: bool) -> f32 {
    let position = progress.clamp(0.0, 1.0) * FRAC_PI_2;
    if fade_in {
        position.sin()
    } else {
        position.cos()
    }
}

#[no_mangle]
pub extern "system" fn Java_com_hexarhythm_AudioEngine_nativeEqualPowerGain(
    _env: JNIEnv<'_>,
    _class: JClass<'_>,
    progress: jfloat,
    fade_in: jboolean,
) -> jfloat {
    equal_power_gain(progress, fade_in != 0)
}

#[cfg(test)]
mod tests {
    use super::equal_power_gain;

    #[test]
    fn fade_in_starts_silent_and_ends_full_volume() {
        assert!(equal_power_gain(0.0, true).abs() < 0.0001);
        assert!((equal_power_gain(1.0, true) - 1.0).abs() < 0.0001);
    }

    #[test]
    fn fade_out_starts_full_and_ends_silent() {
        assert!((equal_power_gain(0.0, false) - 1.0).abs() < 0.0001);
        assert!(equal_power_gain(1.0, false).abs() < 0.0001);
    }

    #[test]
    fn crossfade_has_equal_power_midpoint() {
        let fade_in = equal_power_gain(0.5, true);
        let fade_out = equal_power_gain(0.5, false);
        assert!((fade_in * fade_in + fade_out * fade_out - 1.0).abs() < 0.0001);
    }

    #[test]
    fn progress_is_clamped() {
        assert_eq!(equal_power_gain(-1.0, true), equal_power_gain(0.0, true));
        assert_eq!(equal_power_gain(2.0, false), equal_power_gain(1.0, false));
    }
}
