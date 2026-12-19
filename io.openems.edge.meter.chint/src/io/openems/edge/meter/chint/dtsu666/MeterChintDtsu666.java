package io.openems.edge.meter.chint.dtsu666;

import io.openems.common.channel.AccessMode;
import io.openems.common.channel.Level;
import io.openems.common.channel.PersistencePriority;
import io.openems.common.channel.Unit;
import io.openems.common.types.OpenemsType;
import io.openems.edge.common.channel.Doc;
import io.openems.edge.common.component.OpenemsComponent;
import io.openems.edge.common.modbusslave.ModbusSlave;
import io.openems.edge.common.modbusslave.ModbusSlaveNatureTable;
import io.openems.edge.meter.api.ElectricityMeter;

public interface MeterChintDtsu666 extends ElectricityMeter, OpenemsComponent, ModbusSlave {

	public enum ChannelId implements io.openems.edge.common.channel.ChannelId {
		// Power factors: 1000 = 1.000, not scaled by ctRatio, not inverted.
		TOTAL_POWER_FACTOR(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.NONE) //
				.persistencePriority(PersistencePriority.HIGH)), //
		POWER_FACTOR_L1(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.NONE) //
				.persistencePriority(PersistencePriority.HIGH)), //
		POWER_FACTOR_L2(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.NONE) //
				.persistencePriority(PersistencePriority.HIGH)), //
		POWER_FACTOR_L3(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.NONE) //
				.persistencePriority(PersistencePriority.HIGH)), //
		// Apparent power, primary side (multiplied by ctRatio), never inverted.
		APPARENT_POWER(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.VOLT_AMPERE) //
				.persistencePriority(PersistencePriority.HIGH)), //
		APPARENT_POWER_L1(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.VOLT_AMPERE) //
				.persistencePriority(PersistencePriority.HIGH)), //
		APPARENT_POWER_L2(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.VOLT_AMPERE) //
				.persistencePriority(PersistencePriority.HIGH)), //
		APPARENT_POWER_L3(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.VOLT_AMPERE) //
				.persistencePriority(PersistencePriority.HIGH)), //
		// Line-to-line voltages.
		VOLTAGE_L1_L2(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.MILLIVOLT) //
				.persistencePriority(PersistencePriority.HIGH)), //
		VOLTAGE_L2_L3(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.MILLIVOLT) //
				.persistencePriority(PersistencePriority.HIGH)), //
		VOLTAGE_L3_L1(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.MILLIVOLT) //
				.persistencePriority(PersistencePriority.HIGH)), //
		// Reactive energy per quadrant (Q1Eq..Q4Eq), primary side, not swapped by
		// invert.
		REACTIVE_ENERGY_Q1(Doc.of(OpenemsType.LONG)//
				.unit(Unit.VOLT_AMPERE_REACTIVE_HOURS) //
				.persistencePriority(PersistencePriority.HIGH)), //
		REACTIVE_ENERGY_Q2(Doc.of(OpenemsType.LONG)//
				.unit(Unit.VOLT_AMPERE_REACTIVE_HOURS) //
				.persistencePriority(PersistencePriority.HIGH)), //
		REACTIVE_ENERGY_Q3(Doc.of(OpenemsType.LONG)//
				.unit(Unit.VOLT_AMPERE_REACTIVE_HOURS) //
				.persistencePriority(PersistencePriority.HIGH)), //
		REACTIVE_ENERGY_Q4(Doc.of(OpenemsType.LONG)//
				.unit(Unit.VOLT_AMPERE_REACTIVE_HOURS) //
				.persistencePriority(PersistencePriority.HIGH)), //
		// Meter settings (keyboard parameters 0x0000..0x0007).
		METER_FIRMWARE_VERSION(Doc.of(OpenemsType.INTEGER)//
				.persistencePriority(PersistencePriority.LOW)), //
		METER_WIRING_MODE(Doc.of(OpenemsType.INTEGER)//
				.text("0: three phase four wire, 1: three phase three wire") //
				.persistencePriority(PersistencePriority.LOW)), //
		METER_CT_RATIO(Doc.of(OpenemsType.INTEGER)//
				.persistencePriority(PersistencePriority.LOW)), //
		METER_PT_RATIO(Doc.of(OpenemsType.DOUBLE)//
				.persistencePriority(PersistencePriority.LOW)), //
		// Raw energy registers, primary side, as the meter sees them (not swapped by
		// invert). Their meaning on firmware 132 is not confirmed; not used in sums.
		REGISTER_1020_ENERGY(Doc.of(OpenemsType.LONG)//
				.unit(Unit.CUMULATED_WATT_HOURS) //
				.text("0x1020, manual: ImpEpA; firmware 132: equals total import") //
				.persistencePriority(PersistencePriority.LOW)), //
		REGISTER_1022_ENERGY(Doc.of(OpenemsType.LONG)//
				.unit(Unit.CUMULATED_WATT_HOURS) //
				.text("0x1022, manual: ImpEpB; firmware 132: stays 0") //
				.persistencePriority(PersistencePriority.LOW)), //
		REGISTER_1024_ENERGY(Doc.of(OpenemsType.LONG)//
				.unit(Unit.CUMULATED_WATT_HOURS) //
				.text("0x1024, manual: ImpEpC; firmware 132: stays 0") //
				.persistencePriority(PersistencePriority.LOW)), //
		NET_IMPORT_ENERGY(Doc.of(OpenemsType.LONG)//
				.unit(Unit.CUMULATED_WATT_HOURS) //
				.text("0x1026, manual: NetImpEp") //
				.persistencePriority(PersistencePriority.LOW)), //
		REGISTER_102A_ENERGY(Doc.of(OpenemsType.LONG)//
				.unit(Unit.CUMULATED_WATT_HOURS) //
				.text("0x102A, manual: ExpEpA") //
				.persistencePriority(PersistencePriority.LOW)), //
		REGISTER_102C_ENERGY(Doc.of(OpenemsType.LONG)//
				.unit(Unit.CUMULATED_WATT_HOURS) //
				.text("0x102C, manual: ExpEpB") //
				.persistencePriority(PersistencePriority.LOW)), //
		REGISTER_102E_ENERGY(Doc.of(OpenemsType.LONG)//
				.unit(Unit.CUMULATED_WATT_HOURS) //
				.text("0x102E, manual: ExpEpC") //
				.persistencePriority(PersistencePriority.LOW)), //
		NET_EXPORT_ENERGY(Doc.of(OpenemsType.LONG)//
				.unit(Unit.CUMULATED_WATT_HOURS) //
				.text("0x1030, manual: NetExpEp") //
				.persistencePriority(PersistencePriority.LOW)), //
		// Undocumented live values, raw and unscaled, kept for history until CHINT
		// explains them.
		REGISTER_2032(Doc.of(OpenemsType.FLOAT)//
				.text("0x2032, undocumented, per phase A?") //
				.persistencePriority(PersistencePriority.HIGH)), //
		REGISTER_2034(Doc.of(OpenemsType.FLOAT)//
				.text("0x2034, undocumented, per phase B?") //
				.persistencePriority(PersistencePriority.HIGH)), //
		REGISTER_2036(Doc.of(OpenemsType.FLOAT)//
				.text("0x2036, undocumented, per phase C?") //
				.persistencePriority(PersistencePriority.HIGH)), //
		REGISTER_2046(Doc.of(OpenemsType.FLOAT)//
				.text("0x2046, undocumented") //
				.persistencePriority(PersistencePriority.HIGH)), //
		REGISTER_2048(Doc.of(OpenemsType.FLOAT)//
				.text("0x2048, undocumented") //
				.persistencePriority(PersistencePriority.HIGH)), //
		METER_BAUD_RATE_CODE(Doc.of(OpenemsType.INTEGER)//
				.text("0x002D bAud code, see the manual") //
				.persistencePriority(PersistencePriority.LOW)), //
		METER_ADDRESS(Doc.of(OpenemsType.INTEGER)//
				.text("0x002E Modbus address set on the meter") //
				.persistencePriority(PersistencePriority.LOW)), //
		CT_RATIO_MISMATCH(Doc.of(Level.WARNING)//
				.text("CT ratio on the meter (IrAt) differs from the configured ctRatio")), //
		WIRING_MODE_NOT_FOUR_WIRE(Doc.of(Level.WARNING)//
				.text("Meter is set to three phase three wire (net = 1); this driver expects three phase four wire")), //
		;

		private final Doc doc;

		private ChannelId(Doc doc) {
			this.doc = doc;
		}

		@Override
		public Doc doc() {
			return this.doc;
		}
	}

	/**
	 * Provides a Modbus table for the DTSU666-specific channels.
	 *
	 * @param accessMode filters the Modbus records that should be shown
	 * @return the {@link ModbusSlaveNatureTable}
	 */
	public static ModbusSlaveNatureTable getModbusSlaveNatureTable(AccessMode accessMode) {
		return ModbusSlaveNatureTable.of(MeterChintDtsu666.class, accessMode, 100) //
				.build();
	}
}
