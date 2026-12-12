package io.openems.edge.meter.chint.dtsu666;

import static io.openems.common.types.MeterType.GRID;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.openems.common.channel.Level;
import io.openems.common.exceptions.OpenemsException;
import io.openems.edge.bridge.modbus.api.ModbusComponent;
import io.openems.edge.bridge.modbus.test.DummyModbusBridge;
import io.openems.edge.common.component.OpenemsComponent;
import io.openems.edge.common.test.AbstractComponentTest.TestCase;
import io.openems.edge.common.test.ComponentTest;
import io.openems.edge.meter.api.ElectricityMeter;
import io.openems.edge.meter.api.PhaseRotation;

public class MeterChintDtsu666ImplTest {

	private ComponentTest testBasis;

	/**
	 * Creates a {@link ComponentTest} whose dummy meter has the given CT/PT ratio
	 * registers.
	 *
	 * @param irAt raw IrAt register (0x0006), CT ratio
	 * @param urAt raw UrAt register (0x0007), PT ratio x 10
	 * @return the {@link ComponentTest}
	 */
	private static ComponentTest createTest(int irAt, int urAt) throws OpenemsException, Exception {
		return new ComponentTest(new MeterChintDtsu666Impl()) //
				.addReference("setModbus", new DummyModbusBridge("modbus0") //
						.withRegisters(0x0006, //
								irAt, //
								urAt) //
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
						.withInputRegisters(0x202A, //
								0x4466, 0x0000) //
						.withInputRegisters(0x2044, //
								0x459C, 0x4C00) //
						.withInputRegisters(0x4000, //
								0x45B1, 0x71DF));
	}

	private static MyConfig defaultConfig() {
		return MyConfig.create() //
				.setId("meter0") //
				.setModbusId("modbus0") //
				.setModbusUnitId(1) //
				.setInvert(false) //
				.setPhaseRotation(PhaseRotation.L1_L2_L3) //
				.setType(GRID) //
				.build();
	}

	@BeforeEach
	public void setup() throws OpenemsException, Exception {
		// Direct connection: IrAt = 1, UrAt = 10 (PT ratio 1.0)
		this.testBasis = createTest(1, 10);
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
				// Two LOW-priority tasks (CT/PT ratio and energy) are read on alternating
				// cycles; run one cycle first so both are available.
				.next(new TestCase()) //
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
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER, null) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER_L1, null) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER_L2, null) //
						.output(ElectricityMeter.ChannelId.REACTIVE_POWER_L3, null) //
						.output(ElectricityMeter.ChannelId.VOLTAGE, 230900) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L1, 230900) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L2, 231100) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L3, 230700) //
						.output(MeterChintDtsu666.ChannelId.TOTAL_POWER_FACTOR, 920) //
						.output(MeterChintDtsu666.ChannelId.IR_AT, 1) //
						.output(MeterChintDtsu666.ChannelId.UR_AT, 10) //
						.output(MeterChintDtsu666.ChannelId.CT_RATIO, 1) //
						.output(MeterChintDtsu666.ChannelId.PT_RATIO, 1.0) //
						.output(MeterChintDtsu666.ChannelId.METER_VOLTAGE_L1, 230900) //
						.output(MeterChintDtsu666.ChannelId.METER_VOLTAGE_L2, 231100) //
						.output(MeterChintDtsu666.ChannelId.METER_VOLTAGE_L3, 230700) //
						.output(MeterChintDtsu666.ChannelId.METER_CURRENT_L1, 5250) //
						.output(MeterChintDtsu666.ChannelId.METER_CURRENT_L2, 4700) //
						.output(MeterChintDtsu666.ChannelId.METER_CURRENT_L3, 4100) //
						.output(MeterChintDtsu666.ChannelId.METER_ACTIVE_POWER, 2850) //
						.output(MeterChintDtsu666.ChannelId.METER_ACTIVE_POWER_L1, 1048) //
						.output(MeterChintDtsu666.ChannelId.METER_ACTIVE_POWER_L2, 1089) //
						.output(MeterChintDtsu666.ChannelId.METER_ACTIVE_POWER_L3, 713)) //
				.deactivate();
	}

	@Test
	public void testCtRatio60ScalesCurrentAndPower() throws Exception {
		// 300/5 A current transformer: IrAt = 60
		createTest(60, 10) //
				.activate(defaultConfig()) //
				// Two LOW-priority tasks (CT/PT ratio and energy) are read on alternating
				// cycles; run one cycle first so both are available.
				.next(new TestCase()) //
				.next(new TestCase() //
						.output(MeterChintDtsu666.ChannelId.CT_RATIO, 60) //
						.output(MeterChintDtsu666.ChannelId.PT_RATIO, 1.0) //
						// secondary values unchanged
						.output(MeterChintDtsu666.ChannelId.METER_CURRENT_L1, 5250) //
						.output(MeterChintDtsu666.ChannelId.METER_ACTIVE_POWER, 2850) //
						// current x 60
						.output(ElectricityMeter.ChannelId.CURRENT_L1, 315000) //
						.output(ElectricityMeter.ChannelId.CURRENT_L2, 282000) //
						.output(ElectricityMeter.ChannelId.CURRENT_L3, 246000) //
						.output(ElectricityMeter.ChannelId.CURRENT, 843000) //
						// power x 60
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER, 171000) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L1, 62880) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L2, 65340) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L3, 42780) //
						// voltage unchanged (PT ratio 1.0)
						.output(ElectricityMeter.ChannelId.VOLTAGE_L1, 230900) //
						.output(ElectricityMeter.ChannelId.VOLTAGE, 230900) //
						// frequency, power factor and energy are not scaled
						.output(ElectricityMeter.ChannelId.FREQUENCY, 50015) //
						.output(MeterChintDtsu666.ChannelId.TOTAL_POWER_FACTOR, 920) //
						.output(ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY, 5678234L)) //
				.deactivate();
	}

	@Test
	public void testPtRatioScalesVoltageAndPower() throws Exception {
		// 10 kV / 100 V voltage transformer: UrAt = 1000 (x 0.1 = 100.0)
		createTest(1, 1000) //
				.activate(defaultConfig()) //
				// Two LOW-priority tasks (CT/PT ratio and energy) are read on alternating
				// cycles; run one cycle first so both are available.
				.next(new TestCase()) //
				.next(new TestCase() //
						.output(MeterChintDtsu666.ChannelId.CT_RATIO, 1) //
						.output(MeterChintDtsu666.ChannelId.PT_RATIO, 100.0) //
						// voltage x 100
						.output(ElectricityMeter.ChannelId.VOLTAGE_L1, 23090000) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L2, 23110000) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L3, 23070000) //
						// current unchanged (CT ratio 1)
						.output(ElectricityMeter.ChannelId.CURRENT_L1, 5250) //
						// power x 100
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER, 285000) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L1, 104800)) //
				.deactivate();
	}

	@Test
	public void testCtAndPtRatioWithInvertAndPhaseRotation() throws Exception {
		// IrAt = 60, UrAt = 20 (PT ratio 2.0): power x 120, rotated and inverted
		createTest(60, 20) //
				.activate(MyConfig.create() //
						.setId("meter0") //
						.setModbusId("modbus0") //
						.setModbusUnitId(1) //
						.setInvert(true) //
						.setPhaseRotation(PhaseRotation.L2_L3_L1) //
						.setType(GRID) //
						.build()) //
				// Two LOW-priority tasks (CT/PT ratio and energy) are read on alternating
				// cycles; run one cycle first so both are available.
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
						.output(ElectricityMeter.ChannelId.VOLTAGE_L3, 462200)) //
				.deactivate();
	}

	@Test
	public void testRatioZeroFallsBackToOne() throws Exception {
		// IrAt = 0 and UrAt = 0 are invalid; readings must stay unscaled
		createTest(0, 0) //
				.activate(defaultConfig()) //
				// Two LOW-priority tasks (CT/PT ratio and energy) are read on alternating
				// cycles; run one cycle first so both are available.
				.next(new TestCase()) //
				.next(new TestCase() //
						.output(MeterChintDtsu666.ChannelId.IR_AT, 0) //
						.output(MeterChintDtsu666.ChannelId.UR_AT, 0) //
						.output(MeterChintDtsu666.ChannelId.CT_RATIO, 1) //
						.output(MeterChintDtsu666.ChannelId.PT_RATIO, 1.0) //
						.output(ElectricityMeter.ChannelId.CURRENT_L1, 5250) //
						.output(ElectricityMeter.ChannelId.VOLTAGE_L1, 230900) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER, 2850) //
						.output(ElectricityMeter.ChannelId.ACTIVE_POWER_L1, 1048)) //
				.deactivate();
	}

	@Test
	public void testRatioConversion() {
		assertEquals(1, MeterChintDtsu666Impl.toCtRatio(null));
		assertEquals(1, MeterChintDtsu666Impl.toCtRatio(0));
		assertEquals(1, MeterChintDtsu666Impl.toCtRatio(-5));
		assertEquals(60, MeterChintDtsu666Impl.toCtRatio(60));
		assertEquals(1.0, MeterChintDtsu666Impl.toPtRatio(null), 0.0);
		assertEquals(1.0, MeterChintDtsu666Impl.toPtRatio(0), 0.0);
		assertEquals(1.0, MeterChintDtsu666Impl.toPtRatio(10), 0.0);
		assertEquals(100.0, MeterChintDtsu666Impl.toPtRatio(1000), 0.0);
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
				// Two LOW-priority tasks (CT/PT ratio and energy) are read on alternating
				// cycles; run one cycle first so both are available.
				.next(new TestCase()) //
				.next(new TestCase() //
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
						.output(MeterChintDtsu666.ChannelId.TOTAL_POWER_FACTOR, 920)) //
				.deactivate();
	}
}
