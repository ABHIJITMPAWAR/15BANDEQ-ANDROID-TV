cmake_minimum_required(VERSION 3.22)

project(FifteenBandEQ VERSION 1.0.0)

find_package(JUCE CONFIG QUIET)
if(NOT JUCE_FOUND)
    include(FetchContent)
    FetchContent_Declare(JUCE
        GIT_REPOSITORY https://github.com/juce-framework/JUCE.git
        GIT_TAG 8.0.6
        GIT_SHALLOW TRUE
    )
    set(JUCE_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
    set(JUCE_BUILD_EXTRAS OFF CACHE BOOL "" FORCE)
    FetchContent_MakeAvailable(JUCE)
endif()

set(EQ_PLUGIN_FORMATS Standalone VST3)
if(APPLE)
    list(APPEND EQ_PLUGIN_FORMATS AU)
endif()

juce_add_plugin(FifteenBandEQ
    COMPANY_NAME "Audio Tools"
    BUNDLE_ID "com.audiotools.fifteenbandeq"
    PLUGIN_MANUFACTURER_CODE AuTl
    PLUGIN_CODE Eq15
    PRODUCT_NAME "15-Band Equalizer"
    DESCRIPTION "15-band parametric equalizer"
    FORMATS ${EQ_PLUGIN_FORMATS}
    IS_SYNTH FALSE
    NEEDS_MIDI_INPUT FALSE
    NEEDS_MIDI_OUTPUT FALSE
    IS_MIDI_EFFECT FALSE
    EDITOR_WANTS_KEYBOARD_FOCUS FALSE
    COPY_PLUGIN_AFTER_BUILD FALSE
    VST3_CATEGORIES Fx EQ
)

juce_generate_juce_header(FifteenBandEQ)

target_sources(FifteenBandEQ
    PRIVATE
        processor.cpp
        processor.h
        editor.cpp
        editor.h
)

target_compile_features(FifteenBandEQ PRIVATE cxx_std_17)

target_compile_definitions(FifteenBandEQ
    PUBLIC
        JUCE_WEB_BROWSER=0
        JUCE_USE_CURL=0
        JUCE_VST3_CAN_REPLACE_VST2=0
)

target_link_libraries(FifteenBandEQ
    PRIVATE
        juce::juce_audio_utils
        juce::juce_dsp
    PUBLIC
        juce::juce_recommended_config_flags
        juce::juce_recommended_lto_flags
        juce::juce_recommended_warning_flags
)
