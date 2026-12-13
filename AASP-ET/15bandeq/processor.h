#pragma once

#include <JuceHeader.h>
#include <array>
#include <atomic>

class EqualizerAudioProcessor final : public juce::AudioProcessor
{
public:
    static constexpr int bandCount = 15;
    static const std::array<float, bandCount> bandFrequencies;

    EqualizerAudioProcessor();
    ~EqualizerAudioProcessor() override = default;

    void prepareToPlay(double sampleRate, int samplesPerBlock) override;
    void releaseResources() override;
    bool isBusesLayoutSupported(const BusesLayout& layouts) const override;
    void processBlock(juce::AudioBuffer<float>&, juce::MidiBuffer&) override;

    juce::AudioProcessorEditor* createEditor() override;
    bool hasEditor() const override;

    const juce::String getName() const override;
    bool acceptsMidi() const override;
    bool producesMidi() const override;
    bool isMidiEffect() const override;
    double getTailLengthSeconds() const override;
    int getNumPrograms() override;
    int getCurrentProgram() override;
    void setCurrentProgram(int index) override;
    const juce::String getProgramName(int index) override;
    void changeProgramName(int index, const juce::String& newName) override;

    void getStateInformation(juce::MemoryBlock& destinationData) override;
    void setStateInformation(const void* data, int sizeInBytes) override;

    void getFrequencyResponse(const double* frequencies,
                              double* magnitudes,
                              int numSamples) const noexcept;

    juce::AudioProcessorValueTreeState parameters;

    static juce::String gainParameterID(int band);
    static juce::String bypassParameterID(int band);
    static juce::String globalBypassParameterID();

private:
    using IIRFilter = juce::dsp::IIR::Filter<float>;
    using Coefficients = juce::dsp::IIR::Coefficients<float>;

    static juce::AudioProcessorValueTreeState::ParameterLayout createParameterLayout();
    float getBandGain(int band) const noexcept;
    bool isBandBypassed(int band) const noexcept;

    std::array<std::array<IIRFilter, 2>, bandCount> filters;
    std::array<std::atomic<float>*, bandCount> gainParameters {};
    std::array<std::atomic<float>*, bandCount> bypassParameters {};
    std::atomic<float>* globalBypassParameter = nullptr;
    std::atomic<double> currentSampleRate { 44100.0 };

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR(EqualizerAudioProcessor)
};
