package io.openems.edge.meter.chint.dtsu666;

import static io.openems.common.types.MeterType.GRID;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.openems.common.channel.Level;
import io.openems.common.exceptions.OpenemsException;
import io.openems.common.utils.ReflectionUtils.ReflectionException;
import io.openems.edge.bridge.modbus.api.ModbusComponent;
import io.openems.edge.bridge.modbus.test.DummyModbusBridge;
import io.openems.edge.common.component.OpenemsComponent;
import io.openems.edge.common.test.AbstractComponentTest.TestCase;
import io.openems.edge.common.test.ComponentTest;
import io.openems.edge.meter.api.ElectricityMeter;
import io.openems.edge.meter.api.PhaseRotation;

public class MeterChintDtsu666ImplTest {

	private ComponentTest testBasis;

	@BeforeEach
	public void setup() throws OpenemsException, Exception {
		this.testBasis = new ComponentTest(new MeterChintDtsu666Impl()) //
				.addReference("setModbus", new DummyModbusBridge("modbus0") //
						// REV 132, net 0 (3P4W), IrAt 1, UrAt 10 (PT 1.0)
						.withRegisters(0x0000, settings(1, 0)) //
						// ImpEpA..C (raw) 5678.234, 0, 0 kWh; NetImpEp 0
						.withInputRegisters(0x1020, floats(5678.234F, 0F, 0F, 0F)) //
						// undocumented 0x2032..0x2036 and 0x2046..0x2048
						.withInputRegisters(0x2032, floats(23.5F, 22.75F, 24.25F)) //
						.withInputRegisters(0x2046, floats(1F, 2F)) //
						.withInputRegisters(0x2000, floats(4000F, 4001F, 3999F)) //
						.withInputRegisters(0x2006, //
								0x4510, 0x5000, //
								0x4510, 0x7000, //
								0x4510, 0x3000, //
								0x45A4, 0x1000, //
								0x4592, 0xE000, //
								0x4580, 0x2000, //
								0x46DE, 0xA800, //
								0x4623, 0xC000, //
								0x462A, 0x2800, //
								0x45DE, 0xD000) //
						// Q, Qa, Qb, Qc (x 0.1 var); S, Sa, Sb, Sc (x 0.1 VA)
						.withInputRegisters(0x201A,
								floats(12000F, 4000F, 5000F, 3000F, 31000F, 11200F, 11900F, 8100F)) //
						.withInputRegisters(0x202A, //
								0x4466, 0x0000) //
						// PFa, PFb, PFc (1000 = 1.000), then the undocumented gap
						.withInputRegisters(0x202C, floats(950F, 900F, 880F)) //
						.withInputRegisters(0x2044, //
								0x459C, 0x4C00) //
						.withInputRegisters(0x4000, //
								0x45B1, 0x71DF) //
						// ExpEp 1234.5 kWh, ExpEpA..C 1, 2, 3 kWh, NetExpEp 4 kWh, Q1Eq 100 kvarh
						.withInputRegisters(0x1028, floats(1234.5F, 1F, 2F, 3F, 4F, 100F)) //
						// Q2Eq 2, Q3Eq 3, Q4Eq 40 kvarh; 0 between them
						.withInputRegisters(0x103C, floats(2F, 0F, 0F, 0F, 0F, 3F, 0F, 0F, 0F, 0F, 40F)));
	}

	@Test
	public void testNonInvert() throws Exception {
		this.testBasis //
				.activate(MyConfig.create() //
						.setId("meter0") //
						.setModbusId("modbus0") //
						.setModbusUnitId(1) //
						.setInvert(false) //
						.setPhaseRotation(PhaseRotation.L1_L2_L3) //
						.setType(GRID) //
						.build()) //
				// one LOW task is read per cycle; there are seven
				.next(new TestCase(), 6) //
				.next(new TestCase() //
						.activateStrictMode() //
						.output(OpenemsComponent.ChannelId.STATE, Level.OK) //
						.output(ModbusComponent.ChannelId.MODBUS_COMMUNICATION_FAILED, false) //
						.output(ElectricityMeter.ChannelId.ACTIVE_PRODUCTION_ENERGY, 5678234L) //
						.output(ElectricityMeter.ChannelId.ACTIVE_PRODUCTION_ENERGY_L1, null) //
						.output(ElectricityMeter.ChannelId.ACTIVE_PRODUCTION_ENERGY_L2, null) //
						.output(ElectricityMeter.ChannelId.ACTIVE_PRODUCTION_ENERGY_L3, null) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER, 2850) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L1, 1048) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L2, 1089) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L3, 713) //
						.output(ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY, 1234500L) //
						.output(ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY_L1, null) //
						.output(ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY_L2, null) //
						.output(ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY_L3, null) //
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
						.output(MeterChintDtsu666.ChannelId.APPARENT_POWER, 3100) //
						.output(MeterChintDtsu666.ChannelId.APPARENT_POWER_L1, 1120) //
						.output(MeterChintDtsu666.ChannelId.APPARENT_POWER_L2, 1190) //
						.output(MeterChintDtsu666.ChannelId.APPARENT_POWER_L3, 810) //
						.output(MeterChintDtsu666.ChannelId.VOLTAGE_L1_L2, 400000) //
						.output(MeterChintDtsu666.ChannelId.VOLTAGE_L2_L3, 400100) //
						.output(MeterChintDtsu666.ChannelId.VOLTAGE_L3_L1, 399900) //
						.output(MeterChintDtsu666.ChannelId.REACTIVE_ENERGY_Q1, 100000L) //
						.output(MeterChintDtsu666.ChannelId.REACTIVE_ENERGY_Q2, 2000L) //
						.output(MeterChintDtsu666.ChannelId.REACTIVE_ENERGY_Q3, 3000L) //
						.output(MeterChintDtsu666.ChannelId.REACTIVE_ENERGY_Q4, 40000L) //
						.output(MeterChintDtsu666.ChannelId.METER_FIRMWARE_VERSION, 132) //
						.output(MeterChintDtsu666.ChannelId.METER_WIRING_MODE, 0) //
						.output(MeterChintDtsu666.ChannelId.METER_CT_RATIO, 1) //
						.output(MeterChintDtsu666.ChannelId.METER_PT_RATIO, 1.0) //
						.output(MeterChintDtsu666.ChannelId.METER_BAUD_RATE_CODE, 3) //
						.output(MeterChintDtsu666.ChannelId.METER_ADDRESS, 1) //
						.output(MeterChintDtsu666.ChannelId.REGISTER_1020_ENERGY, 5678234L) //
						.output(MeterChintDtsu666.ChannelId.REGISTER_1022_ENERGY, 0L) //
						.output(MeterChintDtsu666.ChannelId.REGISTER_1024_ENERGY, 0L) //
						.output(MeterChintDtsu666.ChannelId.NET_IMPORT_ENERGY, 0L) //
						.output(MeterChintDtsu666.ChannelId.REGISTER_102A_ENERGY, 1000L) //
						.output(MeterChintDtsu666.ChannelId.REGISTER_102C_ENERGY, 2000L) //
						.output(MeterChintDtsu666.ChannelId.REGISTER_102E_ENERGY, 3000L) //
						.output(MeterChintDtsu666.ChannelId.NET_EXPORT_ENERGY, 4000L) //
						.output(MeterChintDtsu666.ChannelId.REGISTER_2032, 23.5F) //
						.output(MeterChintDtsu666.ChannelId.REGISTER_2034, 22.75F) //
						.output(MeterChintDtsu666.ChannelId.REGISTER_2036, 24.25F) //
						.output(MeterChintDtsu666.ChannelId.REGISTER_2046, 1F) //
						.output(MeterChintDtsu666.ChannelId.REGISTER_2048, 2F) //
						.output(MeterChintDtsu666.ChannelId.CT_RATIO_MISMATCH, false) //
						.output(MeterChintDtsu666.ChannelId.WIRING_MODE_NOT_FOUR_WIRE, false)) //
				.deactivate();
	}

	@Test
	public void testCtRatio() throws Exception {
		this.testBasis //
				.activate(MyConfig.create() //
						.setId("meter0") //
						.setModbusId("modbus0") //
						.setModbusUnitId(1) //
						.setCtRatio(20) //
						.setType(GRID) //
						.build()) //
				// one LOW task is read per cycle; there are seven
				.next(new TestCase(), 6) //
				.next(new TestCase() //
						.output(ElectricityMeter.ChannelId.ACTIVE_PRODUCTION_ENERGY, 113564680L) //
						.output(ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY, 24690000L) //
						// the meter says IrAt 1, the config says 20
						.output(MeterChintDtsu666.ChannelId.METER_CT_RATIO, 1) //
						.output(MeterChintDtsu666.ChannelId.CT_RATIO_MISMATCH, true) //
						.output(MeterChintDtsu666.ChannelId.REACTIVE_ENERGY_Q1, 2000000L) //
						.output(MeterChintDtsu666.ChannelId.REACTIVE_ENERGY_Q4, 800000L) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER, 57000) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L1, 20960) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L2, 21780) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L3, 14260) //
						.output(ElectricityMeter.ChannelId.CURRENT, 281000) //
						.output(ElectricityMeter.ChannelId.CURRENT_L1, 105000) //
						.output(ElectricityMeter.ChannelId.CURRENT_L2, 94000) //
						.output(ElectricityMeter.ChannelId.CURRENT_L3, 82000) //
						.output(ElectricityMeter.ChannelId.FREQUENCY, 50015) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L1, 230900) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L2, 231100) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L3, 230700) //
						.output(MeterChintDtsu666.ChannelId.TOTAL_POWER_FACTOR, 920)) //
				.deactivate();
	}

	@Test
	public void testCtRatioAndInvert() throws Exception {
		this.testBasis //
				.activate(MyConfig.create() //
						.setId("meter0") //
						.setModbusId("modbus0") //
						.setModbusUnitId(1) //
						.setCtRatio(20) //
						.setInvert(true) //
						.setType(GRID) //
						.build()) //
				// one LOW task is read per cycle; there are seven
				.next(new TestCase(), 6) //
				.next(new TestCase() //
						.output(ElectricityMeter.ChannelId.ACTIVE_PRODUCTION_ENERGY, 24690000L) //
						.output(ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY, 113564680L) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER, -57000) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L1, -20960) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L2, -21780) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L3, -14260) //
						.output(ElectricityMeter.ChannelId.CURRENT_L1, 105000)) //
				.deactivate();
	}

	@Test
	public void testCtRatioBelowOneIsRejected() {
		// the test framework wraps the OpenemsException thrown by activate()
		assertThrows(ReflectionException.class, () -> this.testBasis //
				.activate(MyConfig.create() //
						.setId("meter0") //
						.setModbusId("modbus0") //
						.setModbusUnitId(1) //
						.setCtRatio(0) //
						.setType(GRID) //
						.build()));
	}

	@Test
	public void testInvertAndPhaseRotation() throws Exception {
		this.testBasis //
				.activate(MyConfig.create() //
						.setId("meter0") //
						.setModbusId("modbus0") //
						.setModbusUnitId(1) //
						.setInvert(true) //
						.setPhaseRotation(PhaseRotation.L2_L3_L1) //
						.setType(GRID) //
						.build()) //
				// one LOW task is read per cycle; there are seven
				.next(new TestCase(), 6) //
				.next(new TestCase() //
						.output(ElectricityMeter.ChannelId.ACTIVE_PRODUCTION_ENERGY, 1234500L) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER, -2850) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L1, -713) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L2, -1048) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L3, -1089) //
						.output(ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY, 5678234L) //
						.output(ElectricityMeter.ChannelId.CURRENT_L1, 4100) //
						.output(ElectricityMeter.ChannelId.CURRENT_L2, 5250) //
						.output(ElectricityMeter.ChannelId.CURRENT_L3, 4700) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L1, 230700) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L2, 230900) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L3, 231100) //
						.output(MeterChintDtsu666.ChannelId.TOTAL_POWER_FACTOR, 920)) //
				.deactivate();
	}

	/**
	 * Live values from a DTSU666-CT (CT 100/5, IrAt 20) at a site, 19 Dec 2026.
	 * The meter sends secondary-side values, as read with mbpoll.
	 *
	 * @return the {@link DummyModbusBridge}
	 */
	private static DummyModbusBridge liveMeterBridge() {
		return liveMeterBridge(0);
	}

	/**
	 * Live values, with the given wiring mode.
	 *
	 * @param net the wiring mode register 0x0003 (0: 3P4W, 1: 3P3W)
	 * @return the {@link DummyModbusBridge}
	 */
	private static DummyModbusBridge liveMeterBridge(int net) {
		return new DummyModbusBridge("modbus0") //
				// REV 132, net, IrAt 20, UrAt 10 (FC3 holding registers)
				.withRegisters(0x0000, settings(20, net)) //
				.withInputRegisters(0x1020, floats(24.48F, 0F, 0F, 0F)) //
				.withInputRegisters(0x2032, floats(23F, 23F, 23F)) //
				.withInputRegisters(0x2046, floats(0F, 0F)) //
				.withInputRegisters(0x2000, floats(//
						3697F, 3743F, 3771F, // Uab, Ubc, Uca (x 0.1 V)
						2151F, 2118F, 2204F, // Ua, Ub, Uc (x 0.1 V)
						4066F, 3918F, 3899F, // Ia, Ib, Ic (x 0.001 A)
						21254F, 7240F, 6843F, 7170F, // Pt, Pa, Pb, Pc (x 0.1 W)
						10662F, 3788F, 3542F, 3332F, // Qt, Qa, Qb, Qc (x 0.1 var)
						25631F, 8743F, 8296F, 8591F, // St, Sa, Sb, Sc (x 0.1 VA)
						829F, 827F, 824F, 833F)) // PFt, PFa, PFb, PFc (x 0.001)
				.withInputRegisters(0x2044, floats(5003F)) // Freq (x 0.01 Hz)
				.withInputRegisters(0x4000, floats(24.48F)) // mirror of ImpEp (kWh)
				// second live read: ExpEp 0, Q1Eq 12.48 kvarh, Q2..Q4 0
				.withInputRegisters(0x1028, floats(0F, 0F, 0F, 0F, 0F, 12.48F)) //
				.withInputRegisters(0x103C, floats(0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F)); // Q2Eq..Q4Eq
	}

	@Test
	public void testLiveValuesWithCtRatio() throws Exception {
		new ComponentTest(new MeterChintDtsu666Impl()) //
				.addReference("setModbus", liveMeterBridge()) //
				.activate(MyConfig.create() //
						.setId("meter0") //
						.setModbusId("modbus0") //
						.setModbusUnitId(2) //
						.setCtRatio(20) //
						.setType(GRID) //
						.build()) //
				// one LOW task is read per cycle; there are seven
				.next(new TestCase(), 6) //
				.next(new TestCase() //
						.output(MeterChintDtsu666.ChannelId.VOLTAGE_L1_L2, 369700) //
						.output(MeterChintDtsu666.ChannelId.VOLTAGE_L2_L3, 374300) //
						.output(MeterChintDtsu666.ChannelId.VOLTAGE_L3_L1, 377100) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L1, 215100) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L2, 211800) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L3, 220400) //
						.output(ElectricityMeter.ChannelId.CURRENT_L1, 81320) //
						.output(ElectricityMeter.ChannelId.CURRENT_L2, 78360) //
						.output(ElectricityMeter.ChannelId.CURRENT_L3, 77980) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER, 42508) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L1, 14480) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L2, 13686) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L3, 14340) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER, 21324) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER_L1, 7576) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER_L2, 7084) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER_L3, 6664) //
						.output(MeterChintDtsu666.ChannelId.APPARENT_POWER, 51262) //
						.output(MeterChintDtsu666.ChannelId.APPARENT_POWER_L1, 17486) //
						.output(MeterChintDtsu666.ChannelId.APPARENT_POWER_L2, 16592) //
						.output(MeterChintDtsu666.ChannelId.APPARENT_POWER_L3, 17182) //
						.output(MeterChintDtsu666.ChannelId.TOTAL_POWER_FACTOR, 829) //
						.output(MeterChintDtsu666.ChannelId.POWER_FACTOR_L1, 827) //
						.output(MeterChintDtsu666.ChannelId.POWER_FACTOR_L2, 824) //
						.output(MeterChintDtsu666.ChannelId.POWER_FACTOR_L3, 833) //
						.output(ElectricityMeter.ChannelId.FREQUENCY, 50030) //
						.output(ElectricityMeter.ChannelId.ACTIVE_PRODUCTION_ENERGY, 489600L) //
						.output(ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY, 0L) //
						.output(MeterChintDtsu666.ChannelId.REACTIVE_ENERGY_Q1, 249600L) //
						.output(MeterChintDtsu666.ChannelId.REACTIVE_ENERGY_Q2, 0L) //
						.output(MeterChintDtsu666.ChannelId.REACTIVE_ENERGY_Q3, 0L) //
						.output(MeterChintDtsu666.ChannelId.REACTIVE_ENERGY_Q4, 0L) //
						.output(MeterChintDtsu666.ChannelId.METER_FIRMWARE_VERSION, 132) //
						.output(MeterChintDtsu666.ChannelId.METER_WIRING_MODE, 0) //
						.output(MeterChintDtsu666.ChannelId.METER_CT_RATIO, 20) //
						.output(MeterChintDtsu666.ChannelId.METER_PT_RATIO, 1.0) //
						// IrAt 20 = ctRatio 20
						.output(MeterChintDtsu666.ChannelId.CT_RATIO_MISMATCH, false) //
						.output(MeterChintDtsu666.ChannelId.WIRING_MODE_NOT_FOUR_WIRE, false)) //
				.deactivate();
	}

	@Test
	public void testLiveValuesWithCtRatioInvertAndPhaseRotation() throws Exception {
		new ComponentTest(new MeterChintDtsu666Impl()) //
				.addReference("setModbus", liveMeterBridge()) //
				.activate(MyConfig.create() //
						.setId("meter0") //
						.setModbusId("modbus0") //
						.setModbusUnitId(2) //
						.setCtRatio(20) //
						.setInvert(true) //
						.setPhaseRotation(PhaseRotation.L2_L3_L1) //
						.setType(GRID) //
						.build()) //
				// one LOW task is read per cycle; there are seven
				.next(new TestCase(), 6) //
				.next(new TestCase() //
						// meter L1 is source L2, meter L2 is source L3, meter L3 is source L1
						.output(MeterChintDtsu666.ChannelId.VOLTAGE_L2_L3, 369700) //
						.output(MeterChintDtsu666.ChannelId.VOLTAGE_L3_L1, 374300) //
						.output(MeterChintDtsu666.ChannelId.VOLTAGE_L1_L2, 377100) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER, -42508) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L2, -14480) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L3, -13686) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L1, -14340) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER, -21324) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER_L2, -7576) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER_L3, -7084) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER_L1, -6664) //
						// apparent power and power factor are not inverted
						.output(MeterChintDtsu666.ChannelId.APPARENT_POWER, 51262) //
						.output(MeterChintDtsu666.ChannelId.APPARENT_POWER_L2, 17486) //
						.output(MeterChintDtsu666.ChannelId.APPARENT_POWER_L3, 16592) //
						.output(MeterChintDtsu666.ChannelId.APPARENT_POWER_L1, 17182) //
						.output(MeterChintDtsu666.ChannelId.TOTAL_POWER_FACTOR, 829) //
						.output(MeterChintDtsu666.ChannelId.POWER_FACTOR_L2, 827) //
						.output(MeterChintDtsu666.ChannelId.POWER_FACTOR_L3, 824) //
						.output(MeterChintDtsu666.ChannelId.POWER_FACTOR_L1, 833) //
						.output(ElectricityMeter.ChannelId.ACTIVE_PRODUCTION_ENERGY, 0L) //
						.output(ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY, 489600L) //
						// quadrant energies are as the meter sees them, not swapped
						.output(MeterChintDtsu666.ChannelId.REACTIVE_ENERGY_Q1, 249600L)) //
				.deactivate();
	}

	@Test
	public void testWiringModeThreePhaseThreeWire() throws Exception {
		new ComponentTest(new MeterChintDtsu666Impl()) //
				.addReference("setModbus", liveMeterBridge(1)) //
				.activate(MyConfig.create() //
						.setId("meter0") //
						.setModbusId("modbus0") //
						.setModbusUnitId(2) //
						.setCtRatio(20) //
						.setType(GRID) //
						.build()) //
				.next(new TestCase(), 6) //
				.next(new TestCase() //
						.output(MeterChintDtsu666.ChannelId.METER_WIRING_MODE, 1) //
						.output(MeterChintDtsu666.ChannelId.WIRING_MODE_NOT_FOUR_WIRE, true) //
						.output(MeterChintDtsu666.ChannelId.CT_RATIO_MISMATCH, false) //
						.output(OpenemsComponent.ChannelId.STATE, Level.WARNING)) //
				.deactivate();
	}

	@Test
	public void testApparentPowerRangeRejected() throws Exception {
		// the S read is separate from V, I, P, Q; in this one-cycle test the other
		// reads still land (the real bridge may then mark the meter defective)
		new ComponentTest(new MeterChintDtsu666Impl()) //
				.addReference("setModbus", new DummyModbusBridge("modbus0") //
						.withInputRegisters(0x2000, floats(//
								3697F, 3743F, 3771F, 2151F, 2118F, 2204F, 4066F, 3918F, 3899F, //
								21254F, 7240F, 6843F, 7170F, 10662F, 3788F, 3542F, 3332F)) //
						.withInputRegisters(0x202A, floats(829F, 827F, 824F, 833F)) //
						.withInputRegisters(0x2044, floats(5003F))) //
				.activate(MyConfig.create() //
						.setId("meter0") //
						.setModbusId("modbus0") //
						.setModbusUnitId(2) //
						.setCtRatio(20) //
						.setType(GRID) //
						.build()) //
				.next(new TestCase() //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER, 42508) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER, 21324) //
						.output(MeterChintDtsu666.ChannelId.POWER_FACTOR_L1, 827) //
						.output(ElectricityMeter.ChannelId.FREQUENCY, 50030) //
						.output(MeterChintDtsu666.ChannelId.APPARENT_POWER, null) //
						.output(MeterChintDtsu666.ChannelId.APPARENT_POWER_L1, null)) //
				.deactivate();
	}

	/**
	 * Holding registers 0x0000..0x002E: REV 132, net, IrAt, UrAt 10 (PT 1.0), bAud
	 * code 3 at 0x002D and address 1 at 0x002E.
	 *
	 * @param irAt the CT ratio set on the meter
	 * @param net  the wiring mode (0: 3P4W, 1: 3P3W)
	 * @return the register words
	 */
	private static int[] settings(int irAt, int net) {
		final var words = new int[0x2F];
		words[0x00] = 132;
		words[0x03] = net;
		words[0x06] = irAt;
		words[0x07] = 10;
		words[0x2D] = 3;
		words[0x2E] = 1;
		return words;
	}

	/**
	 * Converts float values to big-endian register words (ABCD).
	 *
	 * @param values the float values
	 * @return two register words per value
	 */
	private static int[] floats(float... values) {
		final var words = new int[values.length * 2];
		for (var i = 0; i < values.length; i++) {
			final var bits = Float.floatToIntBits(values[i]);
			words[i * 2] = bits >>> 16 & 0xFFFF;
			words[i * 2 + 1] = bits & 0xFFFF;
		}
		return words;
	}
}
