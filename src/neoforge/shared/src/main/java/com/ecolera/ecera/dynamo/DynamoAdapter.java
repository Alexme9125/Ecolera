package com.ecolera.ecera.dynamo;

import com.ecolera.ecera.api.EceraTelemetryProvider;
import com.ecolera.ecera.api.EceraTelemetryReader;
import com.ecolera.ecera.common.kinetic.KineticDynamo;
import com.ecolera.ecera.solar.EceraSaveBlockEntity;
import com.ecolera.ecera.solar.EceraTagIO;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.Consumer;

abstract class DynamoAdapter extends EceraSaveBlockEntity implements EceraTelemetryProvider {
    final KineticDynamo dynamo;

    DynamoAdapter(BlockPos pos, BlockState state) {
        super(DynamoRegistry.TYPE.get(), pos, state);
        dynamo = new KineticDynamo(((DynamoBlock) state.getBlock()).tier);
    }

    @Override
    protected void saveEcera(EceraTagIO.Writer out) {
        out.putLong("fe", dynamo.stored());
    }

    @Override
    protected void loadEcera(EceraTagIO.Reader in) {
        dynamo.restore(in.getLong("fe", 0L));
    }

    @Override
    public void appendEceraClientTelemetry(
            EceraTelemetryReader tag, Direction face, Consumer<Component> out) {
        out.accept(
                Component.translatable(
                        "gui.ecera.dynamo.flow",
                        tag.getInt("InputKu", 0),
                        tag.getInt("OutputFe", 0)));
        out.accept(
                Component.literal(
                        tag.getInt("StoredFe", 0)
                                + " / "
                                + ((DynamoBlock) getBlockState().getBlock()).tier.capacity
                                + " FE"));
    }
}
