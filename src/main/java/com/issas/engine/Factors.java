package com.issas.engine;

/**
 * Conversion and emission factors used to turn consumption into energy (kWh) and CO2e (kg).
 * Defaults are order-of-magnitude values (IPCC 2006 default factors / net calorific values; Tunisian grid factor
 * from an IEA screening average). They are editable in the Settings page and must be checked against the
 * factors of the organisation's own inventory.
 */
public final class Factors {
    /** kg CO2e per litre of diesel / petrol / LPG, per m3 of natural gas, per kWh of grid electricity. */
    public double efDiesel = 2.68, efGasoline = 2.31, efLpg = 1.56, efGas = 2.0, efGrid = 0.468;
    /** kWh (net calorific value) per litre of diesel / petrol / LPG, per m3 of natural gas. */
    public double kwhDiesel = 10.0, kwhGasoline = 9.1, kwhLpg = 7.1, kwhGas = 9.9;

    public Factors copy() {
        Factors f = new Factors();
        f.efDiesel = efDiesel; f.efGasoline = efGasoline; f.efLpg = efLpg; f.efGas = efGas; f.efGrid = efGrid;
        f.kwhDiesel = kwhDiesel; f.kwhGasoline = kwhGasoline; f.kwhLpg = kwhLpg; f.kwhGas = kwhGas;
        return f;
    }
}
