package ntou.soselab.chatops4msa.Service.DiscordService;

import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.utils.messages.MessageCreateData;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa.ReportQaService;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Traffic.OperatorAnswers;
import ntou.soselab.chatops4msa.Service.NLPService.DialogueTracker;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import java.util.Date;

@Service
public class MessageListener extends ListenerAdapter {
    private final String BOT_ID;
    private final String GUILD_ID;
    private final String CHATOPS_CHANNEL_ID;
    private final DialogueTracker dialogueTracker;
    private final ReportQaService reportQaService;

    @Lazy
    @Autowired
    public MessageListener(Environment env, DialogueTracker dialogueTracker, ReportQaService reportQaService) {
        this.BOT_ID = env.getProperty("discord.application.id");
        this.GUILD_ID = env.getProperty("discord.guild.id");
        this.CHATOPS_CHANNEL_ID = env.getProperty("discord.channel.chatops.id");
        this.dialogueTracker = dialogueTracker;
        this.reportQaService = reportQaService;
    }

    @Override
    public void onMessageReceived(MessageReceivedEvent event) {
        if (event.getAuthor().isBot()) return;

        // Experiment driver signals. A series of runs needs the cluster reset and the chat
        // model switched on the host between runs, and the person sending the Discord
        // commands may have no shell there. A line starting with "!exp" is only written to
        // the log, where a script on the host picks it up, and answered with that script's
        // status file. Nothing else happens here; off unless the directory is configured.
        String raw = event.getMessage().getContentRaw().trim();
        java.nio.file.Path experimentDir = OperatorAnswers.dirOrNull();
        if (experimentDir != null && raw.startsWith("!exp")) {
            System.out.println("[EXPERIMENT] " + raw.substring(4).replaceAll("[^A-Za-z0-9._ -]", "").trim());
            String status = OperatorAnswers.status(experimentDir, 12);
            event.getChannel().sendMessage(status.isEmpty() ? "noted (no status yet)"
                    : "```\n" + status + "\n```").queue();
            return;
        }

        // A message in a report's Q&A thread is a question about that report: no
        // mention needed, and it bypasses the intent flow (which ends in a Perform
        // button — right for an action, wrong for a question). Answered off-thread.
        if (isReportQaQuestion(event)) {
            System.out.println(">>> report Q&A question in thread " + event.getChannel().getId());
            reportQaService.ask(event.getChannel().getId(), event.getAuthor().getId(),
                    event.getAuthor().getName(), event.getMessage().getContentRaw().trim());
            return;
        }

        if (shouldReply(event)) {

            System.out.println(">>> trigger message event");

            System.out.println("[TIME] " + new Date());

            event.getChannel().sendMessage("got it, processing...\n").queue();

            String userId = event.getAuthor().getId();
            String userName = event.getAuthor().getName();
            String userInput = event.getMessage().getContentRaw();

            // remove the mention string (e.g. @ChatOps4Msa-Bot)
            for (Member member : event.getMessage().getMentions().getMembers()) {
                String mentionString = member.getAsMention();
                userInput = userInput.replace(mentionString, "");
            }
            userInput = userInput.trim();

            System.out.println("[DEBUG] Receive Message");
            System.out.println("[User Name] " + userName);
            System.out.println("[User Input] " + userInput);

            try {
                MessageCreateData response = dialogueTracker.sendMessage(userId, userName, userInput);
                event.getChannel().sendMessage(response).queue();

            } catch (Exception e) {
                String errorMessage = "```prolog" + "\n[WARNING] Sorry, The System Is Currently Overloaded With Other Requests.```";
                event.getChannel().sendMessage(errorMessage).queue();
                System.out.println("[Error] maybe the system is currently overloaded with other requests.");
                System.out.println(e.getMessage());
                e.printStackTrace();

            } finally {
                System.out.println("<<< end of current message event");
                System.out.println();
            }
        }
    }

    /** A human message inside a thread the report Q&amp;A opened, in our guild. */
    private boolean isReportQaQuestion(MessageReceivedEvent event) {
        if (!event.isFromGuild()) return false;
        if (!event.getGuild().getId().equals(GUILD_ID)) return false;
        if (!event.getChannelType().isThread()) return false;
        return reportQaService.isQaThread(event.getChannel().getId());
    }

    /**
     * only for the chatops channel (must mention the bot)
     */
    private boolean shouldReply(MessageReceivedEvent event) {
        if (event.getAuthor().isBot()) return false;
        if (!event.isFromGuild()) return false;
        if (!event.getGuild().getId().equals(GUILD_ID)) return false;
        if (!event.getChannel().getId().equals(CHATOPS_CHANNEL_ID)) return false;
        // Has any user mention the bot?
        for (Member member : event.getMessage().getMentions().getMembers()) {
            if (member.getId().equals(BOT_ID)) return true;
        }
        return false;
    }
}
