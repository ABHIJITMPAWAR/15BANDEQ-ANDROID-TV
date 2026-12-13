#include "editor.h"
#include <cmath>

class EqualizerAudioProcessorEditor::ResponseGraph final : public juce::Component,
                                                           private juce::Timer
{
public:
    explicit ResponseGraph(EqualizerAudioProcessor& processorToUse)
        : processor(processorToUse)
    {
        startTimerHz(15);
    }

    void paint(juce::Graphics& graphics) override
    {
        auto bounds = getLocalBounds().toFloat();
        graphics.setColour(juce::Colour(0xff111620));
        graphics.fillRoundedRectangle(bounds, 10.0f);

        constexpr int sampleCount = 512;
        constexpr double minimumFrequency = 20.0;
        constexpr double maximumFrequency = 20000.0;
        std::array<double, sampleCount> frequencies {};
        std::array<double, sampleCount> magnitudes {};

        for (int index = 0; index < sampleCount; ++index)
        {
            const auto proportion = static_cast<double>(index) / (sampleCount - 1);
            frequencies[static_cast<size_t>(index)] =
                minimumFrequency * std::pow(maximumFrequency / minimumFrequency, proportion);
        }
        processor.getFrequencyResponse(frequencies.data(), magnitudes.data(), sampleCount);

        std::array<double, sampleCount> decibels {};
        double maximumAbsoluteDb = 0.0;
        for (int index = 0; index < sampleCount; ++index)
        {
            const auto db = juce::Decibels::gainToDecibels(
                static_cast<float>(magnitudes[static_cast<size_t>(index)]), -120.0f);
            decibels[static_cast<size_t>(index)] = db;
            maximumAbsoluteDb = juce::jmax(maximumAbsoluteDb, static_cast<double>(std::abs(db)));
        }
        const auto rangeDb = juce::jmax(12.0, std::ceil(maximumAbsoluteDb / 6.0) * 6.0);

        auto plot = bounds.reduced(52.0f, 18.0f);
        plot.removeFromBottom(22.0f);
        if (plot.isEmpty())
            return;

        for (int tick = -static_cast<int>(rangeDb); tick <= static_cast<int>(rangeDb);
             tick += static_cast<int>(rangeDb / 2.0))
        {
            const auto y = yForDb(static_cast<float>(tick), plot, static_cast<float>(rangeDb));
            graphics.setColour(tick == 0 ? juce::Colour(0xff596780) : juce::Colour(0xff293244));
            graphics.drawHorizontalLine(juce::roundToInt(y), plot.getX(), plot.getRight());
            graphics.setColour(juce::Colour(0xffaab4c8));
            graphics.setFont(11.0f);
            graphics.drawText(juce::String(tick) + " dB",
                              4, juce::roundToInt(y - 8.0f), 44, 16,
                              juce::Justification::centredRight);
        }

        constexpr std::array<double, 5> frequencyTicks { 20.0, 100.0, 1000.0, 10000.0, 20000.0 };
        constexpr std::array<const char*, 5> tickLabels { "20", "100", "1k", "10k", "20k" };
        for (size_t index = 0; index < frequencyTicks.size(); ++index)
        {
            const auto x = xForFrequency(frequencyTicks[index], plot,
                                         minimumFrequency, maximumFrequency);
            graphics.setColour(juce::Colour(0xff293244));
            graphics.drawVerticalLine(juce::roundToInt(x), plot.getY(), plot.getBottom());
            graphics.setColour(juce::Colour(0xffaab4c8));
            graphics.drawText(tickLabels[index], juce::roundToInt(x - 22.0f),
                              juce::roundToInt(plot.getBottom() + 4.0f), 44, 16,
                              juce::Justification::centred);
        }

        juce::Path response;
        for (int index = 0; index < sampleCount; ++index)
        {
            const auto x = plot.getX() + plot.getWidth() * static_cast<float>(index) /
                                                static_cast<float>(sampleCount - 1);
            const auto y = yForDb(static_cast<float>(decibels[static_cast<size_t>(index)]),
                                  plot, static_cast<float>(rangeDb));
            if (index == 0)
                response.startNewSubPath(x, y);
            else
                response.lineTo(x, y);
        }

        graphics.setColour(juce::Colour(0xff80aaff));
        graphics.strokePath(response, juce::PathStrokeType(2.0f));
    }

private:
    void timerCallback() override
    {
        repaint();
    }

    static float yForDb(float db, juce::Rectangle<float> plot, float rangeDb)
    {
        return plot.getY() + (rangeDb - db) / (rangeDb * 2.0f) * plot.getHeight();
    }

    static float xForFrequency(double frequency, juce::Rectangle<float> plot,
                               double minimumFrequency, double maximumFrequency)
    {
        const auto proportion = std::log(frequency / minimumFrequency) /
                                std::log(maximumFrequency / minimumFrequency);
        return plot.getX() + static_cast<float>(proportion) * plot.getWidth();
    }

    EqualizerAudioProcessor& processor;
};

EqualizerAudioProcessorEditor::EqualizerAudioProcessorEditor(EqualizerAudioProcessor& audioProcessor)
    : AudioProcessorEditor(&audioProcessor), eqProcessor(audioProcessor),
      responseGraph(std::make_unique<ResponseGraph>(audioProcessor))
{
    setSize(1240, 680);
    setResizable(true, true);
    setResizeLimits(850, 560, 1800, 1000);

    title.setText("15-Band Equalizer", juce::dontSendNotification);
    title.setFont(juce::FontOptions(24.0f, juce::Font::bold));
    title.setColour(juce::Label::textColourId, juce::Colour(0xffeef1f8));
    addAndMakeVisible(title);

    subtitle.setText("Stereo peaking EQ  |  Q 1.0  |  +/-12 dB", juce::dontSendNotification);
    subtitle.setFont(juce::FontOptions(13.0f));
    subtitle.setColour(juce::Label::textColourId, juce::Colour(0xffaab4c8));
    addAndMakeVisible(subtitle);

    resetButton.onClick = [this]
    {
        for (int band = 0; band < EqualizerAudioProcessor::bandCount; ++band)
        {
            if (auto* gain = eqProcessor.parameters.getParameter(
                    EqualizerAudioProcessor::gainParameterID(band)))
                gain->setValueNotifyingHost(gain->convertTo0to1(0.0f));

            if (auto* bypass = eqProcessor.parameters.getParameter(
                    EqualizerAudioProcessor::bypassParameterID(band)))
                bypass->setValueNotifyingHost(bypass->convertTo0to1(0.0f));
        }

        if (auto* bypass = eqProcessor.parameters.getParameter(
                EqualizerAudioProcessor::globalBypassParameterID()))
            bypass->setValueNotifyingHost(bypass->convertTo0to1(0.0f));
    };
    addAndMakeVisible(resetButton);

    globalBypassButton.setClickingTogglesState(true);
    globalBypassAttachment = std::make_unique<ButtonAttachment>(
        eqProcessor.parameters, EqualizerAudioProcessor::globalBypassParameterID(),
        globalBypassButton);
    addAndMakeVisible(globalBypassButton);
    addAndMakeVisible(*responseGraph);

    for (int band = 0; band < EqualizerAudioProcessor::bandCount; ++band)
    {
        const auto index = static_cast<size_t>(band);
        auto& slider = gainSliders[index];
        slider.setSliderStyle(juce::Slider::LinearVertical);
        slider.setTextBoxStyle(juce::Slider::TextBoxBelow, false, 48, 20);
        slider.setRange(-12.0, 12.0, 0.5);
        slider.setDoubleClickReturnValue(true, 0.0);
        slider.setColour(juce::Slider::thumbColourId, juce::Colour(0xff80aaff));
        slider.setColour(juce::Slider::trackColourId, juce::Colour(0xff46536b));
        gainAttachments[index] = std::make_unique<SliderAttachment>(
            eqProcessor.parameters, EqualizerAudioProcessor::gainParameterID(band), slider);
        addAndMakeVisible(slider);

        auto& frequency = frequencyLabels[index];
        frequency.setText(frequencyLabel(EqualizerAudioProcessor::bandFrequencies[index]),
                          juce::dontSendNotification);
        frequency.setJustificationType(juce::Justification::centred);
        frequency.setFont(juce::FontOptions(12.0f));
        frequency.setColour(juce::Label::textColourId, juce::Colour(0xffd3daea));
        addAndMakeVisible(frequency);

        auto& bypass = bandBypassButtons[index];
        bypass.setButtonText("Bypass");
        bypass.setClickingTogglesState(true);
        bypassAttachments[index] = std::make_unique<ButtonAttachment>(
            eqProcessor.parameters, EqualizerAudioProcessor::bypassParameterID(band), bypass);
        addAndMakeVisible(bypass);
    }
}

void EqualizerAudioProcessorEditor::paint(juce::Graphics& graphics)
{
    graphics.fillAll(juce::Colour(0xff171c27));
}

void EqualizerAudioProcessorEditor::resized()
{
    auto area = getLocalBounds().reduced(18);
    auto header = area.removeFromTop(54);

    auto actions = header.removeFromRight(290);
    globalBypassButton.setBounds(actions.removeFromRight(150).reduced(4, 8));
    resetButton.setBounds(actions.removeFromRight(100).reduced(4, 8));
    title.setBounds(header.removeFromTop(30));
    subtitle.setBounds(header);

    responseGraph->setBounds(area.removeFromTop(245));
    area.removeFromTop(12);

    const auto cellWidth = area.getWidth() / EqualizerAudioProcessor::bandCount;
    for (int band = 0; band < EqualizerAudioProcessor::bandCount; ++band)
    {
        auto cell = area.removeFromLeft(cellWidth);
        frequencyLabels[static_cast<size_t>(band)].setBounds(cell.removeFromTop(24));
        bandBypassButtons[static_cast<size_t>(band)].setBounds(cell.removeFromBottom(28).reduced(2, 2));
        gainSliders[static_cast<size_t>(band)].setBounds(cell.reduced(2, 0));
    }
}

juce::String EqualizerAudioProcessorEditor::frequencyLabel(float frequency)
{
    if (frequency >= 1000.0f)
        return juce::String(frequency / 1000.0f, frequency >= 10000.0f ? 0 : 1) + " kHz";

    return juce::String(static_cast<int>(frequency)) + " Hz";
}
