#pragma once

#include "processor.h"
#include <array>
#include <memory>

class EqualizerAudioProcessorEditor final : public juce::AudioProcessorEditor
{
public:
    explicit EqualizerAudioProcessorEditor(EqualizerAudioProcessor&);
    ~EqualizerAudioProcessorEditor() override = default;

    void paint(juce::Graphics&) override;
    void resized() override;

private:
    class ResponseGraph;

    using SliderAttachment = juce::AudioProcessorValueTreeState::SliderAttachment;
    using ButtonAttachment = juce::AudioProcessorValueTreeState::ButtonAttachment;

    static juce::String frequencyLabel(float frequency);

    EqualizerAudioProcessor& eqProcessor;
    juce::Label title;
    juce::Label subtitle;
    juce::TextButton resetButton { "Reset" };
    juce::ToggleButton globalBypassButton { "Global bypass" };
    std::unique_ptr<ResponseGraph> responseGraph;

    std::array<juce::Slider, EqualizerAudioProcessor::bandCount> gainSliders;
    std::array<juce::Label, EqualizerAudioProcessor::bandCount> frequencyLabels;
    std::array<juce::ToggleButton, EqualizerAudioProcessor::bandCount> bandBypassButtons;
    std::array<std::unique_ptr<SliderAttachment>, EqualizerAudioProcessor::bandCount> gainAttachments;
    std::array<std::unique_ptr<ButtonAttachment>, EqualizerAudioProcessor::bandCount> bypassAttachments;
    std::unique_ptr<ButtonAttachment> globalBypassAttachment;

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR(EqualizerAudioProcessorEditor)
};
