package io.openems.edge.meter.chint.dtsu666;

import static io.openems.common.types.MeterType.GRID;
import static io.openems.common.utils.ReflectionUtils.getValueViaReflection;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.ghgande.j2mod.modbus.procimg.SimpleProcessImage;

import io.openems.common.channel.Level;
import io.openems.edge.bridge.modbus.api.ModbusComponent;
import io.openems.edge.bridge.modbus.test.DummyModbusBridge;
import io.openems.edge.common.component.OpenemsComponent;
import io.openems.edge.common.test.AbstractComponentTest.TestCase;
import io.openems.edge.common.test.ComponentTest;
import io.openems.edge.meter.api.ElectricityMeter;
import io.openems.edge.meter.api.PhaseRotation;

public class MeterChintDtsu666ImplTest {

	/**
	 * Creates a dummy Modbus bridge with the DTSU666 measurement registers.
	 *
	 * @param irAt raw IrAt register (0x0006), or null for "not available"
	 * @param urAt raw UrAt register (0x0007), or null for "not available"
	 * @return the {@link DummyModbusBridge}
	 */
	private static DummyModbusBridge bridge(Integer irAt, Integer urAt) {
		var bridge = new DummyModbusBridge("modbus0") //
				.withInputRegisters(0x2006, //
						0x4510, 0x5000, // V1 2309.0 x 0.1 V
						0x4510, 0x7000, // V2 2311.0
						0x4510, 0x3000, // V3 2307.0
						0x45A4, 0x1000, // I1 5250.0 mA
						0x4592, 0xE000, // I2 4700.0
						0x4580, 0x2000, // I3 4100.0
						0x46DE, 0xA800, // P 28500.0 x 0.1 W
						0x4623, 0xC000, // P1 10480.0
						0x462A, 0x2800, // P2 10890.0
						0x45DE, 0xD000, // P3 7130.0
						0x463B, 0x8000, // Q 12000.0 x 0.1 var
						0x457A, 0x0000, // Q1 4000.0
						0x459C, 0x4000, // Q2 5000.0
						0x453B, 0x8000) // Q3 3000.0
				.withInputRegisters(0x202A, //
						0x4466, 0x0000, // PF 920.0 x 0.001
						0x446D, 0x8000, // PF1 950.0
						0x4461, 0x0000, // PF2 900.0
						0x445C, 0x0000) // PF3 880.0
				.withInputRegisters(0x2044, //
						0x459C, 0x4C00) //
				.withInputRegisters(0x4000, //
						0x45B1, 0x71DF) // import 5678.234 kWh
				.withInputRegisters(0x1028, //
						0x449A, 0x5225); // export 1234.567 kWh
		if (irAt != null && urAt != null) {
			bridge.withRegisters(0x0006, irAt, urAt);
		}
		return bridge;
	}

	/**
	 * Removes the ratio holding registers 0x0006/0x0007 from the dummy bridge, so
	 * the next FC3 ratio read fails with a Modbus exception (illegal data address)
	 * and its elements are invalidated, as with a real meter that does not answer.
	 *
	 * @param bridge the {@link DummyModbusBridge}
	 */
	private static void removeRatioRegisters(DummyModbusBridge bridge) throws Exception {
		SimpleProcessImage processImage = getValueViaReflection(bridge, "processImage");
		var irAt = processImage.getRegister(0x0006);
		var urAt = processImage.getRegister(0x0007);
		processImage.removeRegister(irAt);
		processImage.removeRegister(urAt);
	}

	private static MyConfig.Builder config() {
		return MyConfig.create() //
				.setId("meter0") //
				.setModbusId("modbus0") //
				.setModbusUnitId(1) //
				.setInvert(false) //
				.setPhaseRotation(PhaseRotation.L1_L2_L3) //
				.setType(GRID);
	}

	private static MyConfig meterConfig() {
		return config().setRatioSource(RatioSource.METER).build();
	}

	/*
	 * Ratio source CONFIG with defaults (CT 1, PT 1.0): exactly the old
	 * behaviour. No ratio register exists on the dummy bridge, so a ratio read
	 * would show up as MODBUS_COMMUNICATION_FAILED.
	 */

	@Test
	public void testNonInvert() throws Exception {
		new ComponentTest(new MeterChintDtsu666Impl()) //
				.addReference("setModbus", bridge(null, null)) //
				.activate(config().build()) //
				.next(new TestCase() //
						.activateStrictMode() //
						.output(OpenemsComponent.ChannelId.STATE, Level.OK) //
						.output(ModbusComponent.ChannelId.MODBUS_COMMUNICATION_FAILED, false) //
						.output(ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY, 5678234L) //
						.output(ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY_L1, null) //
						.output(ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY_L2, null) //
						.output(ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY_L3, null) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER, 2850) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L1, 1048) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L2, 1089) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L3, 713) //
						.output(ElectricityMeter.ChannelId.ACTIVE_PRODUCTION_ENERGY, null) //
						.output(ElectricityMeter.ChannelId.ACTIVE_PRODUCTION_ENERGY_L1, null) //
						.output(ElectricityMeter.ChannelId.ACTIVE_PRODUCTION_ENERGY_L2, null) //
						.output(ElectricityMeter.ChannelId.ACTIVE_PRODUCTION_ENERGY_L3, null) //
						.output(ElectricityMeter.ChannelId.CURRENT, 14050) //
						.output(ElectricityMeter.ChannelId.CURRENT_L1, 5250) //
						.output(ElectricityMeter.ChannelId.CURRENT_L2, 4700) //
						.output(ElectricityMeter.ChannelId.CURRENT_L3, 4100) //
						.output(ElectricityMeter.ChannelId.FREQUENCY, 50015) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER, 1200) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER_L1, 400) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER_L2, 500) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER_L3, 300) //
						.output(ElectricityMeter.ChannelId.VOLTAGE, 230900) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L1, 230900) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L2, 231100) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L3, 230700) //
						.output(MeterChintDtsu666.ChannelId.TOTAL_POWER_FACTOR, 920) //
						.output(MeterChintDtsu666.ChannelId.POWER_FACTOR_L1, 950) //
						.output(MeterChintDtsu666.ChannelId.POWER_FACTOR_L2, 900) //
						.output(MeterChintDtsu666.ChannelId.POWER_FACTOR_L3, 880) //
						// CT/PT channels: configured ratios, no register read
						.output(MeterChintDtsu666.ChannelId.IR_AT, null) //
						.output(MeterChintDtsu666.ChannelId.UR_AT, null) //
						.output(MeterChintDtsu666.ChannelId.CT_RATIO, 1) //
						.output(MeterChintDtsu666.ChannelId.PT_RATIO, 1.0) //
						// the scaling path is not used at all
						.output(MeterChintDtsu666.ChannelId.METER_VOLTAGE_L1, null) //
						.output(MeterChintDtsu666.ChannelId.METER_VOLTAGE_L2, null) //
						.output(MeterChintDtsu666.ChannelId.METER_VOLTAGE_L3, null) //
						.output(MeterChintDtsu666.ChannelId.METER_CURRENT_L1, null) //
						.output(MeterChintDtsu666.ChannelId.METER_CURRENT_L2, null) //
						.output(MeterChintDtsu666.ChannelId.METER_CURRENT_L3, null) //
						.output(MeterChintDtsu666.ChannelId.METER_ACTIVE_POWER, null) //
						.output(MeterChintDtsu666.ChannelId.METER_ACTIVE_POWER_L1, null) //
						.output(MeterChintDtsu666.ChannelId.METER_ACTIVE_POWER_L2, null) //
						.output(MeterChintDtsu666.ChannelId.METER_ACTIVE_POWER_L3, null) //
						.output(MeterChintDtsu666.ChannelId.METER_REACTIVE_POWER, null) //
						.output(MeterChintDtsu666.ChannelId.METER_REACTIVE_POWER_L1, null) //
						.output(MeterChintDtsu666.ChannelId.METER_REACTIVE_POWER_L2, null) //
						.output(MeterChintDtsu666.ChannelId.METER_REACTIVE_POWER_L3, null) //
						.output(MeterChintDtsu666.ChannelId.METER_ACTIVE_ENERGY, null) //
						.output(MeterChintDtsu666.ChannelId.METER_ACTIVE_EXPORT_ENERGY, null)) //
				.next(new TestCase("cycle 2: export energy read (second LOW task)") //
						.output(ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY, 5678234L) //
						.output(ElectricityMeter.ChannelId.ACTIVE_PRODUCTION_ENERGY, 1234567L) //
						.output(MeterChintDtsu666.ChannelId.METER_ACTIVE_EXPORT_ENERGY, null)) //
				.deactivate();
	}

	@Test
	public void testInvertAndPhaseRotation() throws Exception {
		new ComponentTest(new MeterChintDtsu666Impl()) //
				.addReference("setModbus", bridge(null, null)) //
				.activate(config() //
						.setInvert(true) //
						.setPhaseRotation(PhaseRotation.L2_L3_L1) //
						.build()) //
				.next(new TestCase() //
						.output(ModbusComponent.ChannelId.MODBUS_COMMUNICATION_FAILED, false) //
						.output(ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY, null) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER, -2850) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L1, -713) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L2, -1048) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L3, -1089) //
						.output(ElectricityMeter.ChannelId.ACTIVE_PRODUCTION_ENERGY, 5678234L) //
						.output(ElectricityMeter.ChannelId.CURRENT_L1, 4100) //
						.output(ElectricityMeter.ChannelId.CURRENT_L2, 5250) //
						.output(ElectricityMeter.ChannelId.CURRENT_L3, 4700) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L1, 230700) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L2, 230900) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L3, 231100) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER, -1200) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER_L1, -300) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER_L2, -400) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER_L3, -500) //
						// power factor is rotated, but not inverted
						.output(MeterChintDtsu666.ChannelId.TOTAL_POWER_FACTOR, 920) //
						.output(MeterChintDtsu666.ChannelId.POWER_FACTOR_L1, 880) //
						.output(MeterChintDtsu666.ChannelId.POWER_FACTOR_L2, 950) //
						.output(MeterChintDtsu666.ChannelId.POWER_FACTOR_L3, 900)) //
				.next(new TestCase("cycle 2: export energy is consumption when inverted") //
						.output(ElectricityMeter.ChannelId.ACTIVE_PRODUCTION_ENERGY, 5678234L) //
						.output(ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY, 1234567L)) //
				.deactivate();
	}

	/*
	 * Ratio source CONFIG with a CT ratio.
	 */

	@Test
	public void testConfigCtRatio60FromFirstCycle() throws Exception {
		new ComponentTest(new MeterChintDtsu666Impl()) //
				.addReference("setModbus", bridge(null, null)) //
				.activate(config().setCtRatio(60).build()) //
				.next(new TestCase() //
						.output(ModbusComponent.ChannelId.MODBUS_COMMUNICATION_FAILED, false) //
						.output(MeterChintDtsu666.ChannelId.CT_RATIO, 60) //
						.output(MeterChintDtsu666.ChannelId.PT_RATIO, 1.0) //
						.output(ElectricityMeter.ChannelId.CURRENT_L1, 315000) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER, 171000) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L1, 230900) //
						// CT x PT != 1: energy withheld until microgrid-gateway#136
						.output(MeterChintDtsu666.ChannelId.METER_ACTIVE_ENERGY, 5678234L) //
						.output(ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY, null)) //
				.deactivate();
	}

	@Test
	public void testConfigCtRatio60ScalesReactivePowerNotPowerFactor() throws Exception {
		new ComponentTest(new MeterChintDtsu666Impl()) //
				.addReference("setModbus", bridge(null, null)) //
				.activate(config().setCtRatio(60).build()) //
				.next(new TestCase("cycle 1") //
						.output(MeterChintDtsu666.ChannelId.METER_REACTIVE_POWER, 1200.0) //
						.output(MeterChintDtsu666.ChannelId.METER_REACTIVE_POWER_L1, 400.0) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER, 72000) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER_L1, 24000) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER_L2, 30000) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER_L3, 18000) //
						.output(MeterChintDtsu666.ChannelId.TOTAL_POWER_FACTOR, 920) //
						.output(MeterChintDtsu666.ChannelId.POWER_FACTOR_L1, 950) //
						.output(MeterChintDtsu666.ChannelId.POWER_FACTOR_L2, 900) //
						.output(MeterChintDtsu666.ChannelId.POWER_FACTOR_L3, 880)) //
				.next(new TestCase("cycle 2: export energy read") //
						// CT x PT != 1: export energy withheld like import energy until
						// microgrid-gateway#136
						.output(MeterChintDtsu666.ChannelId.METER_ACTIVE_EXPORT_ENERGY, 1234567L) //
						.output(ElectricityMeter.ChannelId.ACTIVE_PRODUCTION_ENERGY, null) //
						.output(ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY, null)) //
				.deactivate();
	}

	@Test
	public void testReactivePowerIsScaledBeforeRounding() throws Exception {
		// secondary total reactive power 1200.04 var x CT 60 = 72002 var (not 72000)
		new ComponentTest(new MeterChintDtsu666Impl()) //
				.addReference("setModbus", bridge(null, null) //
						.withInputRegisters(0x201A, 0x463B, 0x819A)) //
				.activate(config().setCtRatio(60).build()) //
				.next(new TestCase() //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER, 72002)) //
				.deactivate();
	}

	@Test
	public void testInvalidConfigRatioPublishesNothing() throws Exception {
		new ComponentTest(new MeterChintDtsu666Impl()) //
				.addReference("setModbus", bridge(null, null)) //
				.activate(config().setCtRatio(0).build()) //
				.next(new TestCase() //
						.output(MeterChintDtsu666.ChannelId.CT_RATIO, null) //
						.output(MeterChintDtsu666.ChannelId.METER_CURRENT_L1, 5250.0) //
						.output(ElectricityMeter.ChannelId.CURRENT_L1, null) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER, null) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER, null) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER_L1, null) //
						.output(MeterChintDtsu666.ChannelId.POWER_FACTOR_L1, 950) //
						.output(ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY, null)) //
				.deactivate();
	}

	@Test
	public void testPowerIsScaledBeforeRounding() throws Exception {
		// secondary total power 2850.4 W x CT 60 = 171024 W (not 2850 x 60 = 171000)
		new ComponentTest(new MeterChintDtsu666Impl()) //
				.addReference("setModbus", bridge(null, null) //
						.withInputRegisters(0x2012, 0x46DE, 0xB000)) //
				.activate(config().setCtRatio(60).build()) //
				.next(new TestCase() //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER, 171024)) //
				.deactivate();
	}

	@Test
	public void testOverflowPublishesNull() throws Exception {
		// CT 9999 x PT 999.9: 2850 W secondary would be ~2.8e10 W, beyond int
		new ComponentTest(new MeterChintDtsu666Impl()) //
				.addReference("setModbus", bridge(null, null)) //
				.activate(config().setCtRatio(9999).setPtRatio(999.9).build()) //
				.next(new TestCase() //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER, null) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L1, null) //
						// current and voltage still fit
						.output(ElectricityMeter.ChannelId.CURRENT_L1, 52494750) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L1, 230876910)) //
				.deactivate();
	}

	/*
	 * Ratio source METER.
	 */

	@Test
	public void testMeterFirstCycleNeverShowsSecondaryValues() throws Exception {
		// Cycle 1: the HIGH measurement task has run, but the LOW ratio task has
		// not (the energy task takes the LOW slot). Values must be null, never the
		// secondary 5250 mA / 2850 W. Cycle 2: ratio read, values scaled.
		new ComponentTest(new MeterChintDtsu666Impl()) //
				.addReference("setModbus", bridge(60, 10)) //
				.activate(meterConfig()) //
				.next(new TestCase("cycle 1") //
						.output(MeterChintDtsu666.ChannelId.METER_CURRENT_L1, 5250.0) //
						.output(MeterChintDtsu666.ChannelId.METER_ACTIVE_POWER, 2850.0) //
						.output(MeterChintDtsu666.ChannelId.IR_AT, null) //
						.output(MeterChintDtsu666.ChannelId.CT_RATIO, null) //
						.output(ElectricityMeter.ChannelId.CURRENT_L1, null) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L1, null) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER, null) //
						.output(ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY, null)) //
				.next(new TestCase("cycle 2") //
						.output(MeterChintDtsu666.ChannelId.IR_AT, 60) //
						.output(MeterChintDtsu666.ChannelId.CT_RATIO, 60) //
						.output(ElectricityMeter.ChannelId.CURRENT_L1, 315000) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER, 171000)) //
				.deactivate();
	}

	@Test
	public void testMeterNoValuesBeforeFirstRatioRead() throws Exception {
		// Ratio registers are not available (FC3 read fails): no current, voltage or
		// power is published, from cycle 1 on.
		new ComponentTest(new MeterChintDtsu666Impl()) //
				.addReference("setModbus", bridge(null, null)) //
				.activate(meterConfig()) //
				.next(new TestCase("cycle 1") //
						.output(MeterChintDtsu666.ChannelId.CT_RATIO, null) //
						.output(MeterChintDtsu666.ChannelId.METER_CURRENT_L1, 5250.0) //
						.output(ElectricityMeter.ChannelId.CURRENT_L1, null) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L1, null) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER, null)) //
				.next(new TestCase("cycle 2") //
						.output(MeterChintDtsu666.ChannelId.IR_AT, null) //
						.output(MeterChintDtsu666.ChannelId.UR_AT, null) //
						.output(MeterChintDtsu666.ChannelId.CT_RATIO, null) //
						.output(MeterChintDtsu666.ChannelId.PT_RATIO, null) //
						.output(MeterChintDtsu666.ChannelId.METER_CURRENT_L1, 5250.0) //
						.output(MeterChintDtsu666.ChannelId.METER_VOLTAGE_L1, 230900.0) //
						.output(MeterChintDtsu666.ChannelId.METER_ACTIVE_POWER, 2850.0) //
						.output(ElectricityMeter.ChannelId.CURRENT_L1, null) //
						.output(ElectricityMeter.ChannelId.CURRENT, null) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L1, null) //
						.output(ElectricityMeter.ChannelId.VOLTAGE, null) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER, null) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L1, null) //
						.output(ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY, null) //
						// unscaled channels are still published
						.output(ElectricityMeter.ChannelId.FREQUENCY, 50015) //
						.output(MeterChintDtsu666.ChannelId.TOTAL_POWER_FACTOR, 920)) //
				.deactivate();
	}

	@Test
	public void testMeterGoodReadThenFailedReadKeepsScaling() throws Exception {
		var sut = new MeterChintDtsu666Impl();
		sut.setRatioReReadInterval(1); // re-read after every energy read
		var bridge = bridge(60, 10);
		var test = new ComponentTest(sut) //
				.addReference("setModbus", bridge) //
				.activate(meterConfig()) //
				.next(new TestCase()) //
				.next(new TestCase("good read") //
						.output(MeterChintDtsu666.ChannelId.CT_RATIO, 60) //
						.output(ElectricityMeter.ChannelId.CURRENT_L1, 315000) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER, 171000));

		// Ratio registers now return garbage (outside 1-9999): a failed read
		bridge.withRegisters(0x0006, 0xFFFF, 0xFFFF);
		for (var i = 0; i < 8; i++) {
			test.next(new TestCase());
		}
		test.next(new TestCase("after failed re-read") //
				.output(MeterChintDtsu666.ChannelId.IR_AT, 0xFFFF) //
				.output(MeterChintDtsu666.ChannelId.UR_AT, 0xFFFF) //
				.output(MeterChintDtsu666.ChannelId.CT_RATIO, 60) //
				.output(MeterChintDtsu666.ChannelId.PT_RATIO, 1.0) //
				.output(ElectricityMeter.ChannelId.CURRENT_L1, 315000) //
				.output(ElectricityMeter.ChannelId.ACTIVE_POWER, 171000) //
				.output(ElectricityMeter.ChannelId.VOLTAGE_L1, 230900)) //
				.deactivate();
	}

	@Test
	public void testMeterRatioReadStopsAfterRepeatedModbusErrors() throws Exception {
		// The meter does not answer FC3 at 0x0006 (Modbus exception). The LOW slot
		// rotates import energy, ratio and export energy, so the ratio read fails in
		// cycles 2, 5 and 8 and is stopped after the third failure.
		final var n = MeterChintDtsu666Impl.MAX_CONSECUTIVE_RATIO_READ_FAILURES;
		var sut = new MeterChintDtsu666Impl();
		var bridge = bridge(null, null);
		var test = new ComponentTest(sut) //
				.addReference("setModbus", bridge) //
				.activate(meterConfig());
		for (var cycle = 1; cycle < 3 * n - 1; cycle++) {
			test.next(new TestCase("cycle " + cycle) //
					.output(MeterChintDtsu666.ChannelId.CT_RATIO, null) //
					.output(ElectricityMeter.ChannelId.CURRENT_L1, null) //
					.output(ElectricityMeter.ChannelId.ACTIVE_POWER, null));
			assertFalse(sut.isRatioReadStopped(), "stopped too early, cycle " + cycle);
		}
		test.next(new TestCase("cycle " + (3 * n - 1) + ": failure " + n));
		assertTrue(sut.isRatioReadStopped());

		// The meter would now answer, but the ratio is never read again: no current,
		// voltage or power is published, while the unscaled channels still are.
		bridge.withRegisters(0x0006, 60, 10);
		for (var i = 0; i < 6; i++) {
			test.next(new TestCase());
		}
		test.next(new TestCase("after stop") //
				.output(MeterChintDtsu666.ChannelId.IR_AT, null) //
				.output(MeterChintDtsu666.ChannelId.CT_RATIO, null) //
				.output(MeterChintDtsu666.ChannelId.PT_RATIO, null) //
				.output(MeterChintDtsu666.ChannelId.METER_CURRENT_L1, 5250.0) //
				.output(ElectricityMeter.ChannelId.CURRENT_L1, null) //
				.output(ElectricityMeter.ChannelId.VOLTAGE_L1, null) //
				.output(ElectricityMeter.ChannelId.ACTIVE_POWER, null) //
				.output(ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY, null) //
				.output(ElectricityMeter.ChannelId.FREQUENCY, 50015) //
				.output(MeterChintDtsu666.ChannelId.TOTAL_POWER_FACTOR, 920)) //
				.deactivate();
	}

	@Test
	public void testMeterGoodReadThenModbusErrorKeepsLastRatioAndStops() throws Exception {
		var sut = new MeterChintDtsu666Impl();
		sut.setRatioReReadInterval(1); // re-read after every energy read
		var bridge = bridge(60, 10);
		var test = new ComponentTest(sut) //
				.addReference("setModbus", bridge) //
				.activate(meterConfig()) //
				.next(new TestCase("cycle 1: energy, no ratio yet") //
						.output(ElectricityMeter.ChannelId.CURRENT_L1, null) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER, null)) //
				.next(new TestCase("cycle 2: good ratio read") //
						.output(MeterChintDtsu666.ChannelId.IR_AT, 60) //
						.output(MeterChintDtsu666.ChannelId.CT_RATIO, 60) //
						.output(ElectricityMeter.ChannelId.CURRENT_L1, 315000) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER, 171000));

		// The ratio registers stop answering: every re-read is a Modbus exception,
		// which invalidates IrAt/UrAt to null. Values stay scaled by the last good
		// ratio after every failure, never null and never x1.
		removeRatioRegisters(bridge);
		var cycles = 0;
		while (!sut.isRatioReadStopped()) {
			test.next(new TestCase("failing re-read, cycle " + (3 + cycles)) //
					.output(MeterChintDtsu666.ChannelId.CT_RATIO, 60) //
					.output(MeterChintDtsu666.ChannelId.PT_RATIO, 1.0) //
					.output(ElectricityMeter.ChannelId.CURRENT_L1, 315000) //
					.output(ElectricityMeter.ChannelId.ACTIVE_POWER, 171000) //
					.output(ElectricityMeter.ChannelId.VOLTAGE_L1, 230900));
			cycles++;
			assertTrue(cycles <= 4 * MeterChintDtsu666Impl.MAX_CONSECUTIVE_RATIO_READ_FAILURES,
					"ratio read was not stopped");
		}

		// Stopped: a meter that would now report CT 40 is not read again; the last
		// good ratio stays.
		bridge.withRegisters(0x0006, 40, 10);
		for (var i = 0; i < 6; i++) {
			test.next(new TestCase());
		}
		test.next(new TestCase("after stop") //
				.output(MeterChintDtsu666.ChannelId.IR_AT, null) //
				.output(MeterChintDtsu666.ChannelId.CT_RATIO, 60) //
				.output(MeterChintDtsu666.ChannelId.PT_RATIO, 1.0) //
				.output(ElectricityMeter.ChannelId.CURRENT_L1, 315000) //
				.output(ElectricityMeter.ChannelId.ACTIVE_POWER, 171000)) //
				.deactivate();
	}

	@Test
	public void testMeterCtRatio60ScalesCurrentAndPower() throws Exception {
		// 300/5 A current transformer: IrAt = 60
		new ComponentTest(new MeterChintDtsu666Impl()) //
				.addReference("setModbus", bridge(60, 10)) //
				.activate(meterConfig()) //
				.next(new TestCase()) //
				.next(new TestCase() //
						.output(MeterChintDtsu666.ChannelId.CT_RATIO, 60) //
						.output(MeterChintDtsu666.ChannelId.PT_RATIO, 1.0) //
						.output(ElectricityMeter.ChannelId.CURRENT_L1, 315000) //
						.output(ElectricityMeter.ChannelId.CURRENT_L2, 282000) //
						.output(ElectricityMeter.ChannelId.CURRENT_L3, 246000) //
						.output(ElectricityMeter.ChannelId.CURRENT, 843000) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER, 171000) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L1, 62880) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L2, 65340) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L3, 42780) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L1, 230900) //
						.output(ElectricityMeter.ChannelId.VOLTAGE, 230900) //
						.output(ElectricityMeter.ChannelId.FREQUENCY, 50015) //
						.output(MeterChintDtsu666.ChannelId.TOTAL_POWER_FACTOR, 920) //
						// CT x PT != 1: energy withheld until microgrid-gateway#136
						.output(ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY, null)) //
				.deactivate();
	}

	@Test
	public void testMeterPtRatioScalesVoltageAndPower() throws Exception {
		// 10 kV / 100 V voltage transformer: UrAt = 1000 (x 0.1 = 100.0)
		new ComponentTest(new MeterChintDtsu666Impl()) //
				.addReference("setModbus", bridge(1, 1000)) //
				.activate(meterConfig()) //
				.next(new TestCase()) //
				.next(new TestCase() //
						.output(MeterChintDtsu666.ChannelId.CT_RATIO, 1) //
						.output(MeterChintDtsu666.ChannelId.PT_RATIO, 100.0) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L1, 23090000) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L2, 23110000) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L3, 23070000) //
						.output(ElectricityMeter.ChannelId.CURRENT_L1, 5250) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER, 285000) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L1, 104800)) //
				.deactivate();
	}

	@Test
	public void testMeterCtAndPtRatioWithInvertAndPhaseRotation() throws Exception {
		// IrAt = 60, UrAt = 20 (PT ratio 2.0): power x 120, rotated and inverted
		new ComponentTest(new MeterChintDtsu666Impl()) //
				.addReference("setModbus", bridge(60, 20)) //
				.activate(config() //
						.setRatioSource(RatioSource.METER) //
						.setInvert(true) //
						.setPhaseRotation(PhaseRotation.L2_L3_L1) //
						.build()) //
				.next(new TestCase()) //
				.next(new TestCase() //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER, -342000) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L1, -85560) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L2, -125760) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L3, -130680) //
						.output(ElectricityMeter.ChannelId.CURRENT_L1, 246000) //
						.output(ElectricityMeter.ChannelId.CURRENT_L2, 315000) //
						.output(ElectricityMeter.ChannelId.CURRENT_L3, 282000) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L1, 461400) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L2, 461800) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L3, 462200) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER, -144000) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER_L1, -36000) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER_L2, -48000) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER_L3, -60000) //
						.output(MeterChintDtsu666.ChannelId.POWER_FACTOR_L1, 880) //
						.output(MeterChintDtsu666.ChannelId.POWER_FACTOR_L2, 950) //
						.output(MeterChintDtsu666.ChannelId.POWER_FACTOR_L3, 900) //
						.output(ElectricityMeter.ChannelId.ACTIVE_PRODUCTION_ENERGY, null)) //
				.next(new TestCase("cycle 3: export energy read, withheld") //
						.output(MeterChintDtsu666.ChannelId.METER_ACTIVE_EXPORT_ENERGY, 1234567L) //
						.output(ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY, null)) //
				.deactivate();
	}

	@Test
	public void testMeterRatioZeroMeansDirectConnect() throws Exception {
		// IrAt = 0 and UrAt = 0 mean direct connection: readings unscaled, energy
		// published
		new ComponentTest(new MeterChintDtsu666Impl()) //
				.addReference("setModbus", bridge(0, 0)) //
				.activate(meterConfig()) //
				.next(new TestCase()) //
				.next(new TestCase() //
						.output(MeterChintDtsu666.ChannelId.IR_AT, 0) //
						.output(MeterChintDtsu666.ChannelId.UR_AT, 0) //
						.output(MeterChintDtsu666.ChannelId.CT_RATIO, 1) //
						.output(MeterChintDtsu666.ChannelId.PT_RATIO, 1.0) //
						.output(ElectricityMeter.ChannelId.CURRENT_L1, 5250) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L1, 230900) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER, 2850) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L1, 1048) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER, 1200) //
						.output(ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY, 5678234L)) //
				.next(new TestCase("cycle 3: export energy read") //
						.output(ElectricityMeter.ChannelId.ACTIVE_PRODUCTION_ENERGY, 1234567L)) //
				.deactivate();
	}

	@Test
	public void testRatioConversion() {
		// not read / failed read
		assertNull(MeterChintDtsu666Impl.ctRatioFromRegister(null));
		assertNull(MeterChintDtsu666Impl.ptRatioFromRegister(null));
		assertNull(MeterChintDtsu666Impl.nextCtRatio(null, null));
		assertNull(MeterChintDtsu666Impl.nextPtRatio(null, null));
		// valid reads
		assertEquals(Integer.valueOf(60), MeterChintDtsu666Impl.nextCtRatio(60, null));
		assertEquals(Integer.valueOf(9999), MeterChintDtsu666Impl.nextCtRatio(9999, null));
		assertEquals(Double.valueOf(1.0), MeterChintDtsu666Impl.nextPtRatio(10, null));
		assertEquals(Double.valueOf(0.1), MeterChintDtsu666Impl.nextPtRatio(1, null));
		assertEquals(Double.valueOf(999.9), MeterChintDtsu666Impl.nextPtRatio(9999, null));
		// failed read after a good one keeps the last good ratio
		assertEquals(Integer.valueOf(60), MeterChintDtsu666Impl.nextCtRatio(null, 60));
		assertEquals(Double.valueOf(100.0), MeterChintDtsu666Impl.nextPtRatio(null, 100.0));
		// out of range is a failed read
		assertNull(MeterChintDtsu666Impl.ctRatioFromRegister(10000));
		assertNull(MeterChintDtsu666Impl.ctRatioFromRegister(0xFFFF));
		assertNull(MeterChintDtsu666Impl.ptRatioFromRegister(10000));
		assertEquals(Integer.valueOf(60), MeterChintDtsu666Impl.nextCtRatio(0xFFFF, 60));
		assertEquals(Double.valueOf(2.0), MeterChintDtsu666Impl.nextPtRatio(0xFFFF, 2.0));
		// 0 means direct connection
		assertEquals(Integer.valueOf(1), MeterChintDtsu666Impl.nextCtRatio(0, null));
		assertEquals(Integer.valueOf(1), MeterChintDtsu666Impl.nextCtRatio(0, 60));
		assertEquals(Double.valueOf(1.0), MeterChintDtsu666Impl.nextPtRatio(0, null));
		// a new good read replaces the last one
		assertEquals(Integer.valueOf(40), MeterChintDtsu666Impl.nextCtRatio(40, 60));
	}
}
