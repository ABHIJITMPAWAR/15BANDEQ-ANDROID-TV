#include "processor.h"
#include "editor.h"

const std::array<float, EqualizerAudioProcessor::bandCount>
    EqualizerAudioProcessor::bandFrequencies
{
    25.0f, 40.0f, 63.0f, 100.0f, 160.0f,
    250.0f, 400.0f, 630.0f, 1000.0f, 1600.0f,
    2500.0f, 4000.0f, 6300.0f, 10000.0f, 16000.0f
};

EqualizerAudioProcessor::EqualizerAudioProcessor()
    : AudioProcessor(BusesProperties()
                         .withInput("Input", juce::AudioChannelSet::stereo(), true)
                         .withOutput("Output", juce::AudioChannelSet::stereo(), true)),
      parameters(*this, nullptr, "PARAMETERS", createParameterLayout())
{
    for (int band = 0; band < bandCount; ++band)
    {
        gainParameters[static_cast<size_t>(band)] =
            parameters.getRawParameterValue(gainParameterID(band));
        bypassParameters[static_cast<size_t>(band)] =
            parameters.getRawParameterValue(bypassParameterID(band));
    }

    globalBypassParameter = parameters.getRawParameterValue(globalBypassParameterID());
}

void EqualizerAudioProcessor::prepareToPlay(double sampleRate, int)
{
    currentSampleRate.store(sampleRate, std::memory_order_relaxed);

    for (int band = 0; band < bandCount; ++band)
    {
        const auto index = static_cast<size_t>(band);
        auto coefficients = Coefficients::makePeakFilter(
            sampleRate, bandFrequencies[index], 1.0f,
            juce::Decibels::decibelsToGain(getBandGain(band)));

        for (auto& filter : filters[index])
        {
            filter.reset();
            filter.coefficients = coefficients;
        }
    }
}

void EqualizerAudioProcessor::releaseResources()
{
}

bool EqualizerAudioProcessor::isBusesLayoutSupported(const BusesLayout& layouts) const
{
    const auto output = layouts.getMainOutputChannelSet();
    if (output != juce::AudioChannelSet::mono() && output != juce::AudioChannelSet::stereo())
        return false;

    return layouts.getMainInputChannelSet() == output;
}

void EqualizerAudioProcessor::processBlock(juce::AudioBuffer<float>& buffer,
                                           juce::MidiBuffer&)
{
    juce::ScopedNoDenormals noDenormals;

    const auto inputChannels = getTotalNumInputChannels();
    for (auto channel = inputChannels; channel < buffer.getNumChannels(); ++channel)
        buffer.clear(channel, 0, buffer.getNumSamples());

    if (globalBypassParameter->load(std::memory_order_relaxed) > 0.5f)
        return;

    const auto sampleRate = currentSampleRate.load(std::memory_order_relaxed);
    const auto channelsToProcess = juce::jmin(buffer.getNumChannels(), 2);

    for (int band = 0; band < bandCount; ++band)
    {
        const auto index = static_cast<size_t>(band);
        const auto gain = isBandBypassed(band) ? 0.0f : getBandGain(band);
        const auto coefficients = juce::dsp::IIR::ArrayCoefficients<float>::makePeakFilter(
            sampleRate, bandFrequencies[index], 1.0f,
            juce::Decibels::decibelsToGain(gain));
        *filters[index][0].coefficients = coefficients;

        for (int channel = 0; channel < channelsToProcess; ++channel)
        {
            auto& filter = filters[index][static_cast<size_t>(channel)];
            auto* samples = buffer.getWritePointer(channel);
            for (int sample = 0; sample < buffer.getNumSamples(); ++sample)
                samples[sample] = filter.processSample(samples[sample]);
        }
    }
}

juce::AudioProcessorEditor* EqualizerAudioProcessor::createEditor()
{
    return new EqualizerAudioProcessorEditor(*this);
}

bool EqualizerAudioProcessor::hasEditor() const
{
    return true;
}

const juce::String EqualizerAudioProcessor::getName() const
{
    return "15-Band Equalizer";
}

bool EqualizerAudioProcessor::acceptsMidi() const
{
    return false;
}

bool EqualizerAudioProcessor::producesMidi() const
{
    return false;
}

bool EqualizerAudioProcessor::isMidiEffect() const
{
    return false;
}

double EqualizerAudioProcessor::getTailLengthSeconds() const
{
    return 0.0;
}

int EqualizerAudioProcessor::getNumPrograms()
{
    return 1;
}

int EqualizerAudioProcessor::getCurrentProgram()
{
    return 0;
}

void EqualizerAudioProcessor::setCurrentProgram(int)
{
}

const juce::String EqualizerAudioProcessor::getProgramName(int)
{
    return {};
}

void EqualizerAudioProcessor::changeProgramName(int, const juce::String&)
{
}

void EqualizerAudioProcessor::getStateInformation(juce::MemoryBlock& destinationData)
{
    juce::MemoryOutputStream stream(destinationData, false);
    parameters.copyState().writeToStream(stream);
}

void EqualizerAudioProcessor::setStateInformation(const void* data, int sizeInBytes)
{
    const auto state = juce::ValueTree::readFromData(data, static_cast<size_t>(sizeInBytes));
    if (state.isValid() && state.getType() == parameters.state.getType())
        parameters.replaceState(state);
}

void EqualizerAudioProcessor::getFrequencyResponse(const double* frequencies,
                                                   double* magnitudes,
                                                   int numSamples) const noexcept
{
    for (int sample = 0; sample < numSamples; ++sample)
        magnitudes[sample] = 1.0;

    if (globalBypassParameter->load(std::memory_order_relaxed) > 0.5f)
        return;

    const auto sampleRate = currentSampleRate.load(std::memory_order_relaxed);
    for (int band = 0; band < bandCount; ++band)
    {
        if (isBandBypassed(band))
            continue;

        const auto index = static_cast<size_t>(band);
        const auto coefficients = Coefficients::makePeakFilter(
            sampleRate, bandFrequencies[index], 1.0f,
            juce::Decibels::decibelsToGain(getBandGain(band)));

        for (int sample = 0; sample < numSamples; ++sample)
            magnitudes[sample] *= coefficients->getMagnitudeForFrequency(
                frequencies[sample], sampleRate);
    }
}

juce::String EqualizerAudioProcessor::gainParameterID(int band)
{
    return "band" + juce::String(band + 1) + "Gain";
}

juce::String EqualizerAudioProcessor::bypassParameterID(int band)
{
    return "band" + juce::String(band + 1) + "Bypass";
}

juce::String EqualizerAudioProcessor::globalBypassParameterID()
{
    return "globalBypass";
}

juce::AudioProcessorValueTreeState::ParameterLayout
EqualizerAudioProcessor::createParameterLayout()
{
    juce::AudioProcessorValueTreeState::ParameterLayout layout;
    const juce::NormalisableRange<float> gainRange(-12.0f, 12.0f, 0.5f);

    for (int band = 0; band < bandCount; ++band)
    {
        const auto label = juce::String(band + 1);
        layout.add(std::make_unique<juce::AudioParameterFloat>(
            juce::ParameterID { gainParameterID(band), 1 },
            "Band " + label + " Gain", gainRange, 0.0f));
        layout.add(std::make_unique<juce::AudioParameterBool>(
            juce::ParameterID { bypassParameterID(band), 1 },
            "Band " + label + " Bypass", false));
    }

    layout.add(std::make_unique<juce::AudioParameterBool>(
        juce::ParameterID { globalBypassParameterID(), 1 },
        "Global EQ Bypass", false));
    return layout;
}

float EqualizerAudioProcessor::getBandGain(int band) const noexcept
{
    return gainParameters[static_cast<size_t>(band)]->load(std::memory_order_relaxed);
}

bool EqualizerAudioProcessor::isBandBypassed(int band) const noexcept
{
    return bypassParameters[static_cast<size_t>(band)]->load(std::memory_order_relaxed) > 0.5f;
}

juce::AudioProcessor* JUCE_CALLTYPE createPluginFilter()
{
    return new EqualizerAudioProcessor();
}
